package by.ipprpo.library.repository;

/** Хранилище книг временно недоступно. */
public class StorageUnavailableException extends RuntimeException {
    public StorageUnavailableException(String message) {
        super(message);
    }
}
