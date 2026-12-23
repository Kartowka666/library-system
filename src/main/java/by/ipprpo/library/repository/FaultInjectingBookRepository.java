package by.ipprpo.library.repository;

import by.ipprpo.library.model.Book;

import java.util.List;

/** Обёртка над хранилищем, позволяющая имитировать отказ поиска книги. */
public class FaultInjectingBookRepository implements BookRepository {
    private final BookRepository delegate;
    private boolean failing;

    public FaultInjectingBookRepository(BookRepository delegate) {
        this.delegate = delegate;
    }

    public void setFailing(boolean failing) {
        this.failing = failing;
    }

    public boolean isFailing() {
        return failing;
    }

    @Override
    public void save(Book book) {
        delegate.save(book);
    }

    @Override
    public Book findByTitle(String title) {
        if (failing) {
            throw new StorageUnavailableException("Хранилище книг недоступно");
        }
        return delegate.findByTitle(title);
    }

    /** Чтение списка не отказывает, чтобы можно было проверить состояние после сбоя. */
    @Override
    public List<Book> findAll() {
        return delegate.findAll();
    }
}
