package by.ipprpo.library.reliability;

import by.ipprpo.library.model.Reader;
import by.ipprpo.library.notification.ConsoleNotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.time.LocalDate;

import static by.ipprpo.library.reliability.LibraryFixture.title;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Негативные сценарии: отказ не должен менять состояние библиотеки. */
@Tag("reliability")
class NegativeOperationsTest {
    private static final int INVALID_CALLS = 4;
    private final Reader anna = new Reader("Анна");
    private final Reader petr = new Reader("Пётр");
    private LibraryFixture fixture;

    @BeforeEach
    void setUp() {
        fixture = new LibraryFixture(2, LibraryFixture.DAYS, 3, new ConsoleNotificationService());
    }

    @Test
    void unknownBookIsRejected() {
        assertRejected(IllegalArgumentException.class, () -> fixture.library.issueBook("Нет такой", anna));
        assertEquals(1, fixture.errors("validation"));
    }

    @Test
    void issuedBookCannotBeIssuedAgain() {
        fixture.library.issueBook(title(1), anna);

        assertRejected(IllegalStateException.class, () -> fixture.library.issueBook(title(1), petr));
        assertEquals(1, fixture.errors("business"));
    }

    @Test
    void readerLimitCannotBeExceeded() {
        fixture.library.issueBook(title(1), anna);
        fixture.library.issueBook(title(2), anna);

        assertRejected(IllegalStateException.class, () -> fixture.library.issueBook(title(3), anna));
        assertFalse(fixture.library.isIssued(title(3)));
    }

    @Test
    void nothingToIssueWhenAllBooksAreTaken() {
        fixture.library.issueBook(title(1), anna);
        fixture.library.issueBook(title(2), anna);
        fixture.library.issueBook(title(3), petr);

        assertRejected(IllegalStateException.class, () -> fixture.library.issueBook(title(3), new Reader("Олег")));
        assertEquals(0, fixture.library.countAvailableBooks());
    }

    @Test
    void negativeLoanPeriodIsRejected() {
        assertRejected(IllegalArgumentException.class, () -> fixture.library.issueBook(title(1), anna, -1));
    }

    @Test
    void zeroLoanPeriodIsRejected() {
        assertRejected(IllegalArgumentException.class, () -> fixture.library.issueBook(title(1), anna, 0));
    }

    @Test
    void invalidParametersAreRejected() {
        assertRejected(IllegalArgumentException.class, () -> fixture.library.issueBook("  ", anna));
        assertRejected(IllegalArgumentException.class, () -> fixture.library.issueBook(title(1), null));
        assertRejected(IllegalArgumentException.class, () -> fixture.library.issueBook(title(1), new Reader(" ")));
        assertRejected(IllegalArgumentException.class, () -> fixture.library.returnBook(null));
        assertEquals(INVALID_CALLS, fixture.errors("validation"));
    }

    @Test
    void failedExtensionKeepsDueDate() {
        fixture.library.issueBook(title(1), anna);
        LocalDate before = fixture.library.getDueDate(title(1));

        assertRejected(SecurityException.class, () -> fixture.library.extendLoan(title(1), 1, "wrong"));
        assertRejected(IllegalArgumentException.class,
                () -> fixture.library.extendLoan(title(1), -1, LibraryFixture.KEY));
        assertEquals(before, fixture.library.getDueDate(title(1)));
    }

    /** Состояние до, отказ, состояние после; ошибка учтена в метриках. */
    private void assertRejected(Class<? extends Throwable> type, Executable operation) {
        long available = fixture.library.countAvailableBooks();
        double success = fixture.operations("success");
        double errors = fixture.operations("error");

        assertThrows(type, operation);

        assertEquals(available, fixture.library.countAvailableBooks(), "количество доступных книг изменилось");
        assertEquals(success, fixture.operations("success"));
        assertEquals(errors + 1, fixture.operations("error"));
    }
}
