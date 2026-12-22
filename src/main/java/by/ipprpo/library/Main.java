package by.ipprpo.library;

import by.ipprpo.library.config.ApplicationConfig;
import by.ipprpo.library.config.ConfigurationException;
import by.ipprpo.library.metrics.LibraryMetrics;
import by.ipprpo.library.metrics.MetricsServer;
import by.ipprpo.library.model.Book;
import by.ipprpo.library.model.Reader;
import by.ipprpo.library.repository.InMemoryBookRepository;
import by.ipprpo.library.service.LibraryService;
import ch.qos.logback.classic.Level;
import io.micrometer.prometheusmetrics.PrometheusConfig;
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Scanner;

public class Main {
    // 8080 обычно занят Jenkins, поэтому метрики отдаём на 8081
    private static final int METRICS_PORT = 8081;
    private static final String SECRET_VARIABLE = "LIBRARY_EXTEND_KEY";
    private static final int CONFIG_ERROR_CODE = 2;
    private static final List<String> BOOKS = List.of(
            "Война и мир", "Анна Каренина", "Идиот", "Обломов", "Отцы и дети", "Мёртвые души");

    public static void main(String[] args) throws IOException {
        String mode = args.length > 0 ? args[0] : "";
        ApplicationConfig config;
        try {
            config = loadConfig();
        } catch (ConfigurationException e) {
            LoggerFactory.getLogger(Main.class).error("Конфигурация отклонена: {}", e.getMessage());
            System.exit(CONFIG_ERROR_CODE);
            return;
        }

        if ("--check".equals(mode)) {
            System.out.println("Конфигурация окружения '" + config.getEnvironment() + "' корректна");
            return;
        }

        String extendKey = System.getenv(SECRET_VARIABLE);
        boolean hasKey = extendKey != null && !extendKey.isBlank();
        PrometheusMeterRegistry registry = new PrometheusMeterRegistry(PrometheusConfig.DEFAULT);
        LibraryService library = new LibraryService(
                new InMemoryBookRepository(), config, new LibraryMetrics(registry), extendKey);

        if ("--demo".equals(mode)) {
            if (!hasKey) {
                System.out.println("Для демонстрации задайте переменную " + SECRET_VARIABLE);
                System.exit(CONFIG_ERROR_CODE);
            }
            new DemoScenario(library, config).run(extendKey);
            return;
        }

        BOOKS.forEach(title -> library.addBook(new Book(title, "Классик")));
        MetricsServer server = new MetricsServer(METRICS_PORT, registry);
        server.start();
        System.out.println("Метрики: http://localhost:" + METRICS_PORT + "/metrics");
        try {
            runMenu(library);
        } finally {
            server.stop();
        }
    }

    private static ApplicationConfig loadConfig() {
        String path = ApplicationConfig.resolvePath(
                System.getProperty(ApplicationConfig.PATH_PROPERTY),
                System.getenv(ApplicationConfig.PATH_VARIABLE));
        ApplicationConfig config = ApplicationConfig.load(Path.of(path));
        ch.qos.logback.classic.Logger root = (ch.qos.logback.classic.Logger)
                LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
        root.setLevel(Level.toLevel(config.getLoggingLevel()));
        return config;
    }

    private static void runMenu(LibraryService library) {
        Reader reader = new Reader("Иван");
        Scanner scanner = new Scanner(System.in);
        System.out.println("1 - выдать книгу, 2 - вернуть книгу, 3 - недоступная книга,");
        System.out.println("4 - ошибка (нет читателя), 5 - продлить книгу, 0 - выход");
        while (scanner.hasNextLine()) {
            String command = scanner.nextLine().trim();
            if ("0".equals(command)) {
                return;
            }
            try {
                execute(command, library, reader, scanner);
            } catch (IllegalArgumentException | IllegalStateException | SecurityException e) {
                System.out.println("Операция отклонена: " + e.getMessage());
            }
        }
    }

    private static void execute(String command, LibraryService library, Reader reader, Scanner scanner) {
        switch (command) {
            case "1":
                library.issueBook(nextBook(library), reader);
                break;
            case "2":
                library.returnBook(BOOKS.get(0));
                break;
            case "3":
                library.issueBook("Несуществующая книга", reader);
                break;
            case "4":
                library.issueBook(BOOKS.get(0), null);
                break;
            case "5":
                System.out.println("Введите ключ продления:");
                if (scanner.hasNextLine()) {
                    library.extendLoan(BOOKS.get(0), 1, scanner.nextLine().trim());
                }
                break;
            default:
                System.out.println("Неизвестная команда: " + command);
        }
    }

    /** Первая свободная книга; если все на руках, первая из списка. */
    private static String nextBook(LibraryService library) {
        return BOOKS.stream()
                .filter(title -> !library.isIssued(title))
                .findFirst()
                .orElse(BOOKS.get(0));
    }
}
