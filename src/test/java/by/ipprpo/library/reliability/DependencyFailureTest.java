package by.ipprpo.library.reliability;

import by.ipprpo.library.model.Book;
import by.ipprpo.library.model.Reader;
import by.ipprpo.library.notification.FailingNotificationService;
import by.ipprpo.library.notification.SwitchableNotificationService;
import by.ipprpo.library.repository.BookRepository;
import by.ipprpo.library.repository.StorageUnavailableException;
import by.ipprpo.library.service.LibraryService;
import by.ipprpo.library.config.TestConfigs;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static by.ipprpo.library.reliability.LibraryFixture.title;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Отказы зависимостей, непредвиденная ошибка и восстановление после них. */
@Tag("reliability")
class DependencyFailureTest {
    private final Reader reader = new Reader("Анна");

    @Test
    void notificationFailureDoesNotCancelIssue() {
        LibraryFixture fixture = new LibraryFixture(2, LibraryFixture.DAYS, 2, new FailingNotificationService());

        assertDoesNotThrow(() -> fixture.library.issueBook(title(1), reader));

        assertTrue(fixture.library.isIssued(title(1)));
        assertEquals(1, fixture.operations("success"));
        assertEquals(0, fixture.operations("error"));
        assertEquals(1, fixture.errors("dependency"));
    }

    @Test
    void storageFailureRejectsOperationAndServiceRecovers() {
        LibraryFixture fixture = new LibraryFixture(2, LibraryFixture.DAYS, 2, new SwitchableNotificationService());
        fixture.library.issueBook(title(1), reader);

        fixture.repository.setFailing(true);
        assertThrows(StorageUnavailableException.class, () -> fixture.library.issueBook(title(2), reader));
        assertEquals(1, fixture.library.countAvailableBooks());
        assertEquals(1, fixture.errors("dependency"));

        fixture.repository.setFailing(false);
        assertDoesNotThrow(() -> fixture.library.issueBook(title(2), reader));
        assertEquals(0, fixture.library.countAvailableBooks());
        assertEquals(2, fixture.operations("success"));
    }

    @Test
    void unexpectedExceptionIsCountedAsTechnical() {
        LibraryFixture fixture = new LibraryFixture(2, LibraryFixture.DAYS, 0, new SwitchableNotificationService());
        BookRepository broken = new BookRepository() {
            @Override
            public void save(Book book) {
            }

            @Override
            public Book findByTitle(String name) {
                throw new UnsupportedOperationException("сбой в коде хранилища");
            }

            @Override
            public List<Book> findAll() {
                return List.of();
            }
        };
        LibraryService library = new LibraryService(broken, TestConfigs.standard(), fixture.metrics, null);

        assertThrows(UnsupportedOperationException.class, () -> library.issueBook(title(1), reader));
        assertEquals(1, fixture.errors("technical"));
        assertEquals(1, fixture.operations("error"));
    }

    @Test
    void correctOperationWorksAfterBusinessError() {
        LibraryFixture fixture = new LibraryFixture(2, LibraryFixture.DAYS, 2, new SwitchableNotificationService());
        fixture.library.issueBook(title(1), reader);
        assertThrows(IllegalStateException.class, () -> fixture.library.issueBook(title(1), reader));

        assertDoesNotThrow(() -> fixture.library.issueBook(title(2), reader));
    }
}
