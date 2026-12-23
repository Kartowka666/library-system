package by.ipprpo.library;

import by.ipprpo.library.config.ApplicationConfig;
import by.ipprpo.library.model.Book;
import by.ipprpo.library.model.Reader;
import by.ipprpo.library.service.LibraryService;

import java.time.LocalDate;

/** Неинтерактивная демонстрация и Smoke Test: лимит книг, срок выдачи и продление по ключу. */
final class DemoScenario {
    /** Метка версии: измените её, чтобы увидеть, что развернута новая сборка. */
    private static final String RELEASE = "lab9-1.0";

    private final LibraryService library;
    private final ApplicationConfig config;

    DemoScenario(LibraryService library, ApplicationConfig config) {
        this.library = library;
        this.config = config;
    }

    void run(String extendKey) {
expect(false, "rollback");
        Reader reader = new Reader("Демо-читатель");
        int limit = config.getMaxBooksPerReader();
        int period = config.getLoanPeriodDays();
        int total = limit + 1;

        System.out.println("=== Демонстрация, версия: " + RELEASE + " ===");
        System.out.println("Активное окружение: " + config.getEnvironment());
        System.out.println("Лимит книг на читателя: " + limit + ", срок выдачи: " + period + " дн.");

        for (int i = 1; i <= total; i++) {
            library.addBook(new Book("Демо-книга " + i, "Автор"));
        }
        System.out.println("Доступно книг: " + library.countAvailableBooks());

        System.out.println("--- Недопустимый срок выдачи ---");
        expectRejection(() -> library.issueBook("Демо-книга 1", reader, period + 1));

        System.out.println("--- Выдача до лимита: " + limit + " ---");
        for (int i = 1; i <= limit; i++) {
            library.issueBook("Демо-книга " + i, reader);
        }
        System.out.println("Выдано книг: " + limit + ", срок до " + library.getDueDate("Демо-книга 1"));
        System.out.println("Доступно книг: " + library.countAvailableBooks());
        expect(library.countAvailableBooks() == total - limit, "неверное количество доступных книг");

        System.out.println("--- Превышение лимита ---");
        expectRejection(() -> library.issueBook("Демо-книга " + total, reader));

        System.out.println("--- Продление с неверным ключом ---");
        expectRejection(() -> library.extendLoan("Демо-книга 1", 1, extendKey + "-wrong"));

        System.out.println("--- Продление с ключом из окружения ---");
        LocalDate before = library.getDueDate("Демо-книга 1");
        library.extendLoan("Демо-книга 1", 1, extendKey);
        LocalDate after = library.getDueDate("Демо-книга 1");
        System.out.println("Новый срок: " + after);
        expect(after.equals(before.plusDays(1)), "срок выдачи не продлён");

        // Эту строку разбирает scripts/run-verify.ps1
        System.out.println("SMOKE-TEST: PASSED env=" + config.getEnvironment()
                + " maxBooks=" + limit + " loanDays=" + period + " release=" + RELEASE);
    }

    private static void expect(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError("Проверка не пройдена: " + message);
        }
    }

    private static void expectRejection(Runnable operation) {
        try {
            operation.run();
        } catch (IllegalArgumentException | IllegalStateException | SecurityException e) {
            System.out.println("Отклонено, как и ожидалось: " + e.getMessage());
            return;
        }
        throw new AssertionError("Операция должна была быть отклонена");
    }
}
