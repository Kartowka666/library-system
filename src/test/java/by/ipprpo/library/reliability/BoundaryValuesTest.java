package by.ipprpo.library.reliability;

import by.ipprpo.library.config.ApplicationConfig;
import by.ipprpo.library.config.ConfigurationException;
import by.ipprpo.library.config.TestConfigs;
import by.ipprpo.library.model.Reader;
import by.ipprpo.library.notification.ConsoleNotificationService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static by.ipprpo.library.reliability.LibraryFixture.title;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Анализ граничных значений: срок выдачи и лимит книг. */
@Tag("reliability")
class BoundaryValuesTest {
    private static final int MAX_DAYS = 14;
    private static final int MAX_BOOKS = 5;
    private final Reader reader = new Reader("Анна");

    private static LibraryFixture fixture() {
        return new LibraryFixture(MAX_BOOKS, MAX_DAYS, MAX_BOOKS + 1, new ConsoleNotificationService());
    }

    @ParameterizedTest(name = "срок {0} дн. допустим")
    @ValueSource(ints = {1, MAX_DAYS - 1, MAX_DAYS})
    void validLoanPeriod(int days) {
        LibraryFixture fixture = fixture();

        assertDoesNotThrow(() -> fixture.library.issueBook(title(1), reader, days));
        assertEquals(MAX_BOOKS, fixture.library.countAvailableBooks());
    }

    @ParameterizedTest(name = "срок {0} дн. отклоняется")
    @ValueSource(ints = {-1, 0, MAX_DAYS + 1})
    void invalidLoanPeriod(int days) {
        LibraryFixture fixture = fixture();

        assertThrows(IllegalArgumentException.class, () -> fixture.library.issueBook(title(1), reader, days));
        assertEquals(MAX_BOOKS + 1, fixture.library.countAvailableBooks());
    }

    @Test
    void fifthBookIsIssuedAndSixthIsRejected() {
        LibraryFixture fixture = fixture();
        for (int i = 1; i <= MAX_BOOKS; i++) {
            fixture.library.issueBook(title(i), reader);
        }

        assertThrows(IllegalStateException.class,
                () -> fixture.library.issueBook(title(MAX_BOOKS + 1), reader));
        assertEquals(1, fixture.library.countAvailableBooks());
    }

    @ParameterizedTest(name = "лимит {0} допустим")
    @ValueSource(strings = {"1", "20"})
    void validConfiguredLimit(String limit) {
        assertDoesNotThrow(() -> ApplicationConfig.from(TestConfigs.properties(limit, "14")));
    }

    @ParameterizedTest(name = "лимит {0} отклоняется")
    @ValueSource(strings = {"-1", "0", "21"})
    void invalidConfiguredLimit(String limit) {
        assertThrows(ConfigurationException.class,
                () -> ApplicationConfig.from(TestConfigs.properties(limit, "14")));
    }
}
