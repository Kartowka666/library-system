package by.ipprpo.library.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ApplicationConfigTest {

    @Test
    public void testLoadFromFile(@TempDir Path directory) throws IOException {
        Path file = directory.resolve("app.properties");
        Files.writeString(file, "app.environment=dev\nmax.books.per.reader=5\nloan.period.days=3\n");

        ApplicationConfig config = ApplicationConfig.load(file);

        assertEquals("dev", config.getEnvironment());
        assertEquals("5", String.valueOf(config.getMaxBooksPerReader()));
        assertEquals(3, config.getLoanPeriodDays());
        assertEquals("INFO", config.getLoggingLevel());
    }

    @Test
    public void testMissingFile(@TempDir Path directory) {
        assertError(() -> ApplicationConfig.load(directory.resolve("no.properties")), "не найден");
    }

    @Test
    public void testMissingParameter() {
        Properties properties = TestConfigs.properties("2", "14");
        properties.remove("loan.period.days");
        assertError(() -> ApplicationConfig.from(properties), "loan.period.days");
    }

    @Test
    public void testEmptyParameter() {
        assertError(() -> ApplicationConfig.from(TestConfigs.properties(" ", "14")), "max.books.per.reader");
    }

    @Test
    public void testNotNumber() {
        assertError(() -> ApplicationConfig.from(TestConfigs.properties("abc", "14")), "целым числом");
    }

    @Test
    public void testOutOfRange() {
        assertError(() -> ApplicationConfig.from(TestConfigs.properties("0", "14")), "от 1 до");
        assertError(() -> ApplicationConfig.from(TestConfigs.properties("2", "-5")), "от 1 до");
        assertError(() -> ApplicationConfig.from(TestConfigs.properties("2", "1000")), "от 1 до");
    }

    @Test
    public void testUnknownEnvironment() {
        Properties properties = TestConfigs.properties("2", "14");
        properties.setProperty("app.environment", "prod");
        assertError(() -> ApplicationConfig.from(properties), "Неподдерживаемое окружение");
    }

    @Test
    public void testPathPriority() {
        assertEquals("a.properties", ApplicationConfig.resolvePath("a.properties", "b.properties"));
        assertEquals("b.properties", ApplicationConfig.resolvePath(null, "b.properties"));
        assertError(() -> ApplicationConfig.resolvePath(null, ""), "Не задан путь");
    }

    private static void assertError(Runnable action, String expectedText) {
        ConfigurationException exception = assertThrows(ConfigurationException.class, action::run);
        assertTrue(exception.getMessage().contains(expectedText), exception.getMessage());
    }
}
