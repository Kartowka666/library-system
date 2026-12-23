package by.ipprpo.library.service;

import by.ipprpo.library.config.ApplicationConfig;
import by.ipprpo.library.metrics.ErrorType;
import by.ipprpo.library.metrics.LibraryMetrics;
import by.ipprpo.library.model.Book;
import by.ipprpo.library.model.Loan;
import by.ipprpo.library.model.Reader;
import by.ipprpo.library.notification.ConsoleNotificationService;
import by.ipprpo.library.notification.NotificationService;
import by.ipprpo.library.repository.BookRepository;
import by.ipprpo.library.repository.StorageUnavailableException;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

public class LibraryService {
    private static final Logger logger = LoggerFactory.getLogger(LibraryService.class);

    private final BookRepository repository;

    private final LibraryMetrics metrics;

    private final ApplicationConfig config;

    private final String extendKey;

    private final NotificationService notifications;

    private final Map<Book, Loan> loans = new HashMap<>();

    /**
     * @param extendKey секретный ключ продления; null или пустая строка отключают продление
     */
    public LibraryService(BookRepository repository, ApplicationConfig config,
                          LibraryMetrics metrics, String extendKey) {
        this(repository, config, metrics, extendKey, new ConsoleNotificationService());
    }

    public LibraryService(BookRepository repository, ApplicationConfig config, LibraryMetrics metrics,
                          String extendKey, NotificationService notifications) {
        this.notifications = notifications;
        this.repository = repository;
        this.config = config;
        this.metrics = metrics;
        this.extendKey = extendKey;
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

    /** Выдаёт книгу на срок из конфигурации. */
    public void issueBook(String title, Reader reader) {
        issueBook(title, reader, config.getLoanPeriodDays());
    }

    public void issueBook(String title, Reader reader, int days) {
        execute("выдача", () -> doIssue(title, reader, days));
    }

    /** Ожидаемые отказы журналируются на месте проверки, здесь только технические сбои. */
    private void execute(String name, Runnable operation) {
        metrics.recordOperation(() -> {
            try {
                operation.run();
            } catch (IllegalArgumentException | IllegalStateException | SecurityException e) {
                throw e;
            } catch (StorageUnavailableException e) {
                logger.error("Операция '{}' не выполнена: {}", name, e.getMessage());
                throw e;
            } catch (RuntimeException e) {
                logger.error("Непредвиденная ошибка операции '{}'", name, e);
                throw e;
            }
        });
    }

    private void doIssue(String title, Reader reader, int days) {
        logger.info("Запрос на выдачу книги: '{}', читатель {}",
                title, reader != null ? reader.getName() : "null");

        if (StringUtils.isBlank(title)) {
            logger.warn("Ошибка выдачи: пустое название книги");
            throw new IllegalArgumentException("Название книги не может быть пустым");
        }
        if (reader == null) {
            logger.warn("Ошибка выдачи: читатель не указан");
            throw new IllegalArgumentException("Читатель не может быть null");
        }
        if (StringUtils.isBlank(reader.getName())) {
            logger.warn("Ошибка выдачи: пустое имя читателя");
            throw new IllegalArgumentException("Имя читателя не может быть пустым");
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

        checkDays(days);
        if (countBooks(reader) >= config.getMaxBooksPerReader()) {
            logger.warn("Отказ: читатель {} уже взял максимум книг ({})",
                    reader.getName(), config.getMaxBooksPerReader());
            throw new IllegalStateException("Превышен лимит книг на читателя: "
                    + config.getMaxBooksPerReader());
        }

        book.setIssued(true);
        Loan loan = new Loan(reader.getName(), LocalDate.now().plusDays(days));
        loans.put(book, loan);
        metrics.bookIssued();
        logger.info("Книга '{}' успешно выдана читателю {} до {}", title, reader.getName(), loan.getDueDate());
        notifyReader(reader.getName() + ", вам выдана книга '" + title + "' до " + loan.getDueDate());
    }

    /** Уведомление не критично: при его отказе выдача не отменяется. */
    private void notifyReader(String message) {
        try {
            notifications.sendNotification(message);
        } catch (RuntimeException e) {
            metrics.recordError(ErrorType.DEPENDENCY);
            logger.warn("Уведомление не отправлено: {}. Выдача книги сохранена", e.getMessage());
        }
    }

    public void returnBook(String title) {
        execute("возврат", () -> doReturn(title));
    }

    private void doReturn(String title) {
        logger.info("Запрос на возврат книги: '{}'", title);

        if (StringUtils.isBlank(title)) {
            logger.warn("Ошибка возврата: пустое название книги");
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
        loans.remove(book);
        metrics.bookReturned();
        logger.info("Книга '{}' успешно возвращена", title);
    }

    /** Продлевает срок выдачи. Операция доступна только с правильным ключом. */
    public void extendLoan(String title, int days, String key) {
        execute("продление", () -> doExtend(title, days, key));
    }

    private void doExtend(String title, int days, String key) {
        logger.info("Запрос на продление книги: '{}' на {} дн.", title, days);
        checkKey(key);
        checkDays(days);

        Book book = repository.findByTitle(title);
        Loan loan = requireLoan(book, title);
        LocalDate dueDate = loan.getDueDate().plusDays(days);
        loans.put(book, new Loan(loan.getReaderName(), dueDate));
        logger.info("Срок выдачи книги '{}' продлён до {}", title, dueDate);
    }

    public boolean isIssued(String title) {
        return repository.findAll().stream()
                .anyMatch(book -> book.getTitle().equalsIgnoreCase(title) && book.isIssued());
    }

    /** Количество книг, которые сейчас не находятся на руках. */
    public long countAvailableBooks() {
        return repository.findAll().stream()
                .filter(book -> !book.isIssued())
                .count();
    }

    public LocalDate getDueDate(String title) {
        return findLoan(title).getDueDate();
    }

    private Loan findLoan(String title) {
        return requireLoan(repository.findByTitle(title), title);
    }

    private Loan requireLoan(Book book, String title) {
        Loan loan = book == null ? null : loans.get(book);
        if (loan == null) {
            logger.warn("Книга '{}' не находится на руках", title);
            throw new IllegalStateException("Книга '" + title + "' не находится на руках!");
        }
        return loan;
    }

    private long countBooks(Reader reader) {
        return loans.values().stream()
                .filter(loan -> loan.getReaderName().equals(reader.getName()))
                .count();
    }

    private void checkDays(int days) {
        if (days < 1 || days > config.getLoanPeriodDays()) {
            logger.warn("Недопустимый срок: {} дн. (разрешено от 1 до {})", days, config.getLoanPeriodDays());
            throw new IllegalArgumentException("Недопустимый срок выдачи: " + days);
        }
    }

    private void checkKey(String key) {
        if (extendKey == null || extendKey.isBlank()) {
            logger.error("Продление отключено: ключ доступа не настроен");
            throw new SecurityException("Ключ продления не настроен");
        }
        if (key == null || !MessageDigest.isEqual(extendKey.getBytes(StandardCharsets.UTF_8),
                key.getBytes(StandardCharsets.UTF_8))) {
            logger.warn("Отказ в продлении: неверный ключ доступа");
            throw new SecurityException("Неверный ключ доступа");
        }
    }
}
