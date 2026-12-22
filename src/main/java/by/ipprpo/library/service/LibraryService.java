package by.ipprpo.library.service;

import by.ipprpo.library.metrics.LibraryMetrics;
import by.ipprpo.library.model.Book;
import by.ipprpo.library.model.Reader;
import by.ipprpo.library.repository.BookRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class LibraryService {
    private static final Logger logger = LoggerFactory.getLogger(LibraryService.class);

    private final BookRepository repository;

    private final LibraryMetrics metrics;

    public LibraryService(BookRepository repository) {
        this(repository, new LibraryMetrics(new SimpleMeterRegistry()));
    }

    public LibraryService(BookRepository repository, LibraryMetrics metrics) {
        this.repository = repository;
        this.metrics = metrics;
    }

    public void addBook(Book book) {
        if (book == null) {
            logger.error("Ошибка добавления: книга не может быть null");
            throw new IllegalArgumentException("Книга не может быть null");
        }
        if (StringUtils.isBlank(book.getTitle())) {
            logger.error("Ошибка добавления: пустое название книги");
            throw new IllegalArgumentException("Название книги не может быть пустым");
        }
        if (StringUtils.isBlank(book.getAuthor())) {
            logger.error("Ошибка добавления: пустой автор книги");
            throw new IllegalArgumentException("Автор книги не может быть пустым");
        }
        repository.save(book);
        logger.info("Книга добавлена в библиотеку: '{}', автор {}",
                book.getTitle(), book.getAuthor());
    }

    public void issueBook(String title, Reader reader) {
        metrics.recordOperation(() -> doIssue(title, reader));
    }

    private void doIssue(String title, Reader reader) {
        logger.info("Запрос на выдачу книги: '{}', читатель {}",
                title, reader != null ? reader.getName() : "null");

        if (StringUtils.isBlank(title)) {
            logger.error("Ошибка выдачи: пустое название книги");
            throw new IllegalArgumentException("Название книги не может быть пустым");
        }
        if (reader == null) {
            logger.error("Ошибка выдачи: читатель не указан");
            throw new IllegalArgumentException("Читатель не может быть null");
        }

        Book book = repository.findByTitle(title);
        if (book == null) {
            logger.warn("Попытка выдать недоступную книгу: '{}' не найдена в библиотеке", title);
            metrics.bookUnavailable();
            throw new IllegalArgumentException("Книга не найдена: " + title);
        }

        if (book.isIssued()) {
            logger.warn("Попытка выдать книгу '{}', которая уже находится на руках", title);
            metrics.bookUnavailable();
            throw new IllegalStateException("Книга '" + title + "' уже находится на руках!");
        }

        book.setIssued(true);
        metrics.bookIssued();
        logger.info("Книга '{}' успешно выдана читателю {}", title, reader.getName());
    }

    public void returnBook(String title) {
        metrics.recordOperation(() -> doReturn(title));
    }

    private void doReturn(String title) {
        logger.info("Запрос на возврат книги: '{}'", title);

        if (StringUtils.isBlank(title)) {
            logger.error("Ошибка возврата: пустое название книги");
            throw new IllegalArgumentException("Название книги не может быть пустым");
        }

        Book book = repository.findByTitle(title);
        if (book == null) {
            logger.warn("Попытка вернуть недоступную книгу: '{}' не найдена в библиотеке", title);
            metrics.bookUnavailable();
            throw new IllegalArgumentException("Книга не найдена: " + title);
        }

        if (!book.isIssued()) {
            logger.warn("Попытка вернуть книгу '{}', которая не была выдана", title);
            metrics.bookUnavailable();
            throw new IllegalStateException("Книга '" + title + "' не находится на руках!");
        }

        book.setIssued(false);
        metrics.bookReturned();
        logger.info("Книга '{}' успешно возвращена", title);
    }
}