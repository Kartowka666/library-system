package by.ipprpo.library.service;

import by.ipprpo.library.config.TestConfigs;
import by.ipprpo.library.metrics.LibraryMetrics;
import by.ipprpo.library.model.Book;
import by.ipprpo.library.model.Reader;
import by.ipprpo.library.repository.InMemoryBookRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class AvailableBooksTest {

    @Test
    public void testAvailableCountFollowsIssueAndReturn() {
        LibraryService library = new LibraryService(new InMemoryBookRepository(),
                TestConfigs.standard(), new LibraryMetrics(new SimpleMeterRegistry()), null);
        library.addBook(new Book("A", "автор"));
        library.addBook(new Book("B", "автор"));
        assertEquals(3, library.countAvailableBooks());

        library.issueBook("A", new Reader("Анна"));
        assertEquals(1, library.countAvailableBooks());

        library.returnBook("A");
        assertEquals(2L, library.countAvailableBooks(), "после возврата книга снова доступна");
    }
}
