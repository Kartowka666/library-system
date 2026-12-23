package by.ipprpo.library;

import by.ipprpo.library.config.ApplicationConfig;
import by.ipprpo.library.config.ConfigurationException;
import by.ipprpo.library.metrics.LibraryMetrics;
import by.ipprpo.library.metrics.MetricsServer;
import by.ipprpo.library.model.Book;
import by.ipprpo.library.model.Reader;
import by.ipprpo.library.notification.SwitchableNotificationService;
import by.ipprpo.library.repository.FaultInjectingBookRepository;
import by.ipprpo.library.repository.InMemoryBookRepository;
import by.ipprpo.library.repository.StorageUnavailableException;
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
    /** Сколько секунд держать /metrics после ошибки конфигурации, чтобы Prometheus их забрал. */
    private static final String HOLD_PROPERTY = "metrics.hold.seconds";
    private static final long MILLIS_IN_SECOND = 1000L;
    private static final List<String> BOOKS = List.of(
            "Война и мир", "Анна Каренина", "Идиот", "Обломов", "Отцы и дети", "Мёртвые души");

    public static void main(String[] args) throws IOException {
        String mode = args.length > 0 ? args[0] : "";
        PrometheusMeterRegistry registry = new PrometheusMeterRegistry(PrometheusConfig.DEFAULT);
        LibraryMetrics metrics = new LibraryMetrics(registry);
        ApplicationConfig config;
        try {
            config = loadConfig();
        } catch (ConfigurationException e) {
            int code = StartupErrorReporter.report(e, metrics);
            holdMetrics(registry);
            System.exit(code);
            return;
        }

        if ("--check".equals(mode)) {
            System.out.println("Конфигурация окружения '" + config.getEnvironment() + "' корректна");
            return;
        }

        String extendKey = System.getenv(SECRET_VARIABLE);
        boolean hasKey = extendKey != null && !extendKey.isBlank();
        FaultInjectingBookRepository repository =
                new FaultInjectingBookRepository(new InMemoryBookRepository());
        SwitchableNotificationService notifications = new SwitchableNotificationService();
        LibraryService library = new LibraryService(repository, config, metrics, extendKey, notifications);

        if ("--demo".equals(mode)) {
            if (!hasKey) {
                System.out.println("Для демонстрации задайте переменную " + SECRET_VARIABLE);
                System.exit(StartupErrorReporter.EXIT_CODE);
            }
            new DemoScenario(library, config).run(extendKey);
            return;
        }

        BOOKS.forEach(title -> library.addBook(new Book(title, "Классик")));
        MetricsServer server = new MetricsServer(METRICS_PORT, registry);
        server.start();
        System.out.println("Метрики: http://localhost:" + METRICS_PORT + "/metrics");
        try {
            runMenu(library, repository, notifications);
        } finally {
            server.stop();
        }
    }

    private static void holdMetrics(PrometheusMeterRegistry registry) throws IOException {
        int seconds = Integer.getInteger(HOLD_PROPERTY, 0);
        if (seconds <= 0) {
            return;
        }
        MetricsServer server = new MetricsServer(METRICS_PORT, registry);
        server.start();
        System.out.println("Метрики ошибки доступны " + seconds + " с: http://localhost:" + METRICS_PORT + "/metrics");
        try {
            Thread.sleep(seconds * MILLIS_IN_SECOND);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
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

    private static void runMenu(LibraryService library, FaultInjectingBookRepository repository,
                                SwitchableNotificationService notifications) {
        Reader reader = new Reader("Иван");
        Scanner scanner = new Scanner(System.in);
        printHelp();
        while (scanner.hasNextLine()) {
            String command = scanner.nextLine().trim();
            if ("0".equals(command)) {
                return;
            }
            try {
                if ("8".equals(command)) {
                    notifications.setFailing(!notifications.isFailing());
                    System.out.println("Отказ службы уведомлений: " + onOff(notifications.isFailing()));
                } else if ("9".equals(command)) {
                    repository.setFailing(!repository.isFailing());
                    System.out.println("Отказ хранилища: " + onOff(repository.isFailing()));
                } else if ("s".equalsIgnoreCase(command)) {
                    System.out.println("Доступно книг: " + library.countAvailableBooks() + " из " + BOOKS.size());
                } else {
                    execute(command, library, reader, scanner);
                }
            } catch (IllegalArgumentException | IllegalStateException | SecurityException
                     | StorageUnavailableException e) {
                System.out.println("Операция отклонена: " + e.getMessage());
            }
        }
    }

    private static void printHelp() {
        System.out.println("1 - выдать свободную книгу, 2 - вернуть книгу, 3 - несуществующая книга");
        System.out.println("4 - выдача без читателя, 5 - продлить книгу, 6 - выдать на заданный срок");
        System.out.println("7 - повторно выдать занятую книгу");
        System.out.println("8 - вкл/выкл отказ уведомлений, 9 - вкл/выкл отказ хранилища");
        System.out.println("s - состояние, 0 - выход");
    }

    private static String onOff(boolean value) {
        return value ? "ВКЛЮЧЕН" : "выключен";
    }

    private static void execute(String command, LibraryService library, Reader reader, Scanner scanner) {
        switch (command) {
            case "1":
                library.issueBook(freeBook(library), reader);
                break;
            case "2":
                library.returnBook(issuedBook(library));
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
                    library.extendLoan(issuedBook(library), 1, scanner.nextLine().trim());
                }
                break;
            case "6":
                issueForDays(library, reader, scanner);
                break;
            case "7":
                library.issueBook(issuedBook(library), reader);
                break;
            default:
                System.out.println("Неизвестная команда: " + command);
        }
    }

    private static void issueForDays(LibraryService library, Reader reader, Scanner scanner) {
        System.out.println("Введите срок в днях:");
        if (!scanner.hasNextLine()) {
            return;
        }
        String text = scanner.nextLine().trim();
        int days;
        try {
            days = Integer.parseInt(text);
        } catch (NumberFormatException e) {
            System.out.println("Срок должен быть целым числом: " + text);
            return;
        }
        library.issueBook(freeBook(library), reader, days);
    }

    /** Первая свободная книга; если все на руках, первая из списка. */
    private static String freeBook(LibraryService library) {
        return BOOKS.stream()
                .filter(title -> !library.isIssued(title))
                .findFirst()
                .orElse(BOOKS.get(0));
    }

    /** Первая выданная книга; если таких нет, первая из списка. */
    private static String issuedBook(LibraryService library) {
        return BOOKS.stream()
                .filter(library::isIssued)
                .findFirst()
                .orElse(BOOKS.get(0));
    }
}
