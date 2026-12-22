package by.ipprpo.library.config;

import java.util.Properties;

/** Конфигурации для тестов, не зависящие от файлов в config/. */
public final class TestConfigs {
    public static ApplicationConfig standard() {
        return from("2", "14");
    }

    private static ApplicationConfig from(String maxBooks, String days) {
        return ApplicationConfig.from(properties(maxBooks, days));
    }

    private TestConfigs() {
    }

    public static Properties properties(String maxBooks, String days) {
        Properties properties = new Properties();
        properties.setProperty("app.environment", "test");
        properties.setProperty("max.books.per.reader", maxBooks);
        properties.setProperty("loan.period.days", days);
        return properties;
    }

    public static ApplicationConfig create(int maxBooks, int days) {
        return ApplicationConfig.from(properties(String.valueOf(maxBooks), String.valueOf(days)));
    }
}
