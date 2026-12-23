package by.ipprpo.library.metrics;

import by.ipprpo.library.config.TestConfigs;
import by.ipprpo.library.model.Book;
import by.ipprpo.library.model.Reader;
import by.ipprpo.library.repository.InMemoryBookRepository;
import by.ipprpo.library.service.LibraryService;
import io.micrometer.prometheusmetrics.PrometheusConfig;
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class LibraryMetricsTest {

    @Test
    public void testMetricsChangeAfterOperations() {
        PrometheusMeterRegistry registry = new PrometheusMeterRegistry(PrometheusConfig.DEFAULT);
        LibraryService library = new LibraryService(new InMemoryBookRepository(),
                TestConfigs.standard(), new LibraryMetrics(registry), null);
        library.addBook(new Book("1984", "Оруэлл"));
        Reader reader = new Reader("Иван");

        library.issueBook("1984", reader);
        assertThrows(IllegalStateException.class, () -> library.issueBook("1984", reader));
        library.returnBook("1984");

        String scrape = registry.scrape();
        assertTrue(scrape.contains("application_operations_total{result=\"success\"} 2.0"), scrape);
        assertTrue(scrape.contains("application_operations_total{result=\"error\"} 1.0"), scrape);
        assertTrue(scrape.contains("application_errors_total{type=\"business\"} 1.0"), scrape);
        assertTrue(scrape.contains("library_books_issued_total 1.0"), scrape);
        assertTrue(scrape.contains("library_books_returned_total 1.0"), scrape);
        assertTrue(scrape.contains("library_books_unavailable_attempts_total 1.0"), scrape);
    }
}
