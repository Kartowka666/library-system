package by.ipprpo.library.service;

import by.ipprpo.library.config.TestConfigs;
import by.ipprpo.library.metrics.LibraryMetrics;
import by.ipprpo.library.model.Book;
import by.ipprpo.library.model.Reader;
import by.ipprpo.library.repository.InMemoryBookRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class LoanRulesTest {
    private static final String KEY = "unit-test-key";
    private static final int LONG_PERIOD = 14;
    private static final int TOO_MANY_DAYS = 4;
    private static final int EXTENDED_DAYS = 5;
    private final Reader reader = new Reader("Анна");

    private static LibraryService library(int maxBooks, int days, String key) {
        LibraryService library = new LibraryService(new InMemoryBookRepository(),
                TestConfigs.create(maxBooks, days), new LibraryMetrics(new SimpleMeterRegistry()), key);
        library.addBook(new Book("A", "автор"));
        library.addBook(new Book("B", "автор"));
        return library;
    }

    @Test
    public void testLimitComesFromConfigAndReturnFreesIt() {
        LibraryService library = library(1, LONG_PERIOD, KEY);
        library.issueBook("A", reader);

        assertThrows(IllegalStateException.class, () -> library.issueBook("B", reader));

        library.returnBook("A");
        library.issueBook("B", reader);
    }

    @Test
    public void testDueDateComesFromConfig() {
        LibraryService library = library(2, 3, KEY);
        library.issueBook("A", reader);

        assertEquals(LocalDate.now().plusDays(3), library.getDueDate("A"));
    }

    @Test
    public void testInvalidLoanDays() {
        LibraryService library = library(2, 3, KEY);

        assertThrows(IllegalArgumentException.class, () -> library.issueBook("A", reader, 0));
        assertThrows(IllegalArgumentException.class, () -> library.issueBook("A", reader, TOO_MANY_DAYS));
    }

    @Test
    public void testExtendWithCorrectKey() {
        LibraryService library = library(2, 3, KEY);
        library.issueBook("A", reader);

        library.extendLoan("A", 2, KEY);

        assertEquals(LocalDate.now().plusDays(EXTENDED_DAYS), library.getDueDate("A"));
    }

    @Test
    public void testExtendRejected() {
        LibraryService library = library(2, 3, KEY);
        library.issueBook("A", reader);

        assertThrows(SecurityException.class, () -> library.extendLoan("A", 2, "wrong"));
        assertThrows(SecurityException.class, () -> library.extendLoan("A", 2, null));
        assertEquals(LocalDate.now().plusDays(3), library.getDueDate("A"));
    }

    @Test
    public void testExtendDisabledWithoutSecret() {
        LibraryService library = library(2, 3, null);
        library.issueBook("A", reader);

        assertThrows(SecurityException.class, () -> library.extendLoan("A", 2, KEY));
    }
}
