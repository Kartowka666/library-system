package by.ipprpo.library.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;

/** Загрузка, преобразование и проверка настроек приложения. */
public final class ApplicationConfig {
    public static final String PATH_PROPERTY = "app.config";
    public static final String PATH_VARIABLE = "APP_CONFIG";

    private static final Logger logger = LoggerFactory.getLogger(ApplicationConfig.class);
    private static final List<String> ENVIRONMENTS = List.of("dev", "test");
    private static final List<String> LOG_LEVELS = List.of("DEBUG", "INFO", "WARN", "ERROR");
    private static final String DEFAULT_LOG_LEVEL = "INFO";
    private static final int MAX_BOOKS_LIMIT = 20;
    private static final int MAX_LOAN_DAYS = 60;

    private final String environment;
    private final int maxBooksPerReader;
    private final int loanPeriodDays;
    private final String loggingLevel;

    private ApplicationConfig(Properties properties) {
        environment = readEnvironment(properties);
        maxBooksPerReader = readNumber(properties, "max.books.per.reader", MAX_BOOKS_LIMIT);
        loanPeriodDays = readNumber(properties, "loan.period.days", MAX_LOAN_DAYS);
        loggingLevel = readLoggingLevel(properties);
    }

    /** Системное свойство -Dapp.config имеет приоритет над переменной APP_CONFIG. */
    public static String resolvePath(String systemProperty, String variable) {
        if (systemProperty != null && !systemProperty.isBlank()) {
            return systemProperty.trim();
        }
        if (variable != null && !variable.isBlank()) {
            return variable.trim();
        }
        throw new ConfigurationException("Не задан путь к конфигурации: укажите -D" + PATH_PROPERTY
                + "=config/dev.properties или переменную " + PATH_VARIABLE);
    }

    public static ApplicationConfig load(Path path) {
        if (!Files.isRegularFile(path)) {
            throw new ConfigurationException("Файл конфигурации не найден: " + path.toAbsolutePath());
        }
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            properties.load(reader);
        } catch (IOException e) {
            throw new ConfigurationException("Не удалось прочитать файл конфигурации: " + path, e);
        }
        ApplicationConfig config = from(properties);
        logger.info("Конфигурация загружена из {}", path);
        logger.info("Окружение: {}, лимит книг на читателя: {}, срок выдачи: {} дн., уровень логов: {}",
                config.environment, config.maxBooksPerReader, config.loanPeriodDays, config.loggingLevel);
        return config;
    }

    public static ApplicationConfig from(Properties properties) {
        return new ApplicationConfig(properties);
    }

    private static String readRequired(Properties properties, String key) {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new ConfigurationException("Отсутствует обязательный параметр: " + key);
        }
        return value.trim();
    }

    private static String readEnvironment(Properties properties) {
        String value = readRequired(properties, "app.environment");
        if (!ENVIRONMENTS.contains(value)) {
            throw new ConfigurationException("Неподдерживаемое окружение: '" + value
                    + "', допустимы: " + ENVIRONMENTS);
        }
        return value;
    }

    private static int readNumber(Properties properties, String key, int max) {
        String value = readRequired(properties, key);
        int number;
        try {
            number = Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new ConfigurationException("Параметр " + key + " должен быть целым числом, получено: '"
                    + value + "'", e);
        }
        if (number < 1 || number > max) {
            throw new ConfigurationException("Параметр " + key + " должен быть от 1 до " + max
                    + ", получено: " + number);
        }
        return number;
    }

    private static String readLoggingLevel(Properties properties) {
        String value = properties.getProperty("logging.level", DEFAULT_LOG_LEVEL).trim();
        if (!LOG_LEVELS.contains(value)) {
            throw new ConfigurationException("Недопустимый logging.level: '" + value
                    + "', допустимы: " + LOG_LEVELS);
        }
        return value;
    }

    public String getEnvironment() {
        return environment;
    }

    public int getMaxBooksPerReader() {
        return maxBooksPerReader;
    }

    public int getLoanPeriodDays() {
        return loanPeriodDays;
    }

    public String getLoggingLevel() {
        return loggingLevel;
    }
}
