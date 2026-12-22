package by.ipprpo.library;

import by.ipprpo.library.metrics.LibraryMetrics;
import by.ipprpo.library.metrics.MetricsServer;
import by.ipprpo.library.model.Book;
import by.ipprpo.library.model.Reader;
import by.ipprpo.library.repository.BookRepository;
import by.ipprpo.library.repository.InMemoryBookRepository;
import by.ipprpo.library.service.LibraryService;
import io.micrometer.prometheusmetrics.PrometheusConfig;
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry;

import java.io.IOException;
import java.util.Scanner;

public class Main {
    // 8080 обычно занят Jenkins, поэтому метрики отдаём на 8081
    private static final int METRICS_PORT = 8081;
    private static final String BOOK = "Война и мир";

    public static void main(String[] args) throws IOException {
        PrometheusMeterRegistry registry = new PrometheusMeterRegistry(PrometheusConfig.DEFAULT);
        BookRepository repository = new InMemoryBookRepository();
        LibraryService library = new LibraryService(repository, new LibraryMetrics(registry));
        library.addBook(new Book(BOOK, "Толстой"));

        MetricsServer server = new MetricsServer(METRICS_PORT, registry);
        server.start();
        System.out.println("Метрики: http://localhost:" + METRICS_PORT + "/metrics");
        try {
            runMenu(library);
        } finally {
            server.stop();
        }
    }

    private static void runMenu(LibraryService library) {
        Reader reader = new Reader("Иван");
        Scanner scanner = new Scanner(System.in);
        System.out.println("1 - выдать книгу, 2 - вернуть книгу, 3 - недоступная книга,");
        System.out.println("4 - ошибка (нет читателя), 0 - выход");
        while (scanner.hasNextLine()) {
            String command = scanner.nextLine().trim();
            if ("0".equals(command)) {
                return;
            }
            try {
                execute(command, library, reader);
            } catch (IllegalArgumentException | IllegalStateException e) {
                System.out.println("Операция отклонена, подробности в логе выше");
            }
        }
    }

    private static void execute(String command, LibraryService library, Reader reader) {
        switch (command) {
            case "1":
                library.issueBook(BOOK, reader);
                break;
            case "2":
                library.returnBook(BOOK);
                break;
            case "3":
                library.issueBook("Несуществующая книга", reader);
                break;
            case "4":
                library.issueBook(BOOK, null);
                break;
            default:
                System.out.println("Неизвестная команда: " + command);
        }
    }
}
