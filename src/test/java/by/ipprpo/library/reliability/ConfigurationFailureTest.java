package by.ipprpo.library.reliability;

import by.ipprpo.library.StartupErrorReporter;
import by.ipprpo.library.config.ApplicationConfig;
import by.ipprpo.library.config.ConfigurationException;
import by.ipprpo.library.metrics.LibraryMetrics;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Ошибка загрузки конфигурации попадает в журнал и метрики. */
@Tag("reliability")
class ConfigurationFailureTest {

    @Test
    void brokenConfigurationIsLoggedAndCounted(@TempDir Path directory) throws IOException {
        Path file = directory.resolve("bad.properties");
        Files.writeString(file, "app.environment=test\nmax.books.per.reader=abc\nloan.period.days=14\n");
        ConfigurationException error =
                assertThrows(ConfigurationException.class, () -> ApplicationConfig.load(file));

        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        Logger logger = (Logger) LoggerFactory.getLogger(StartupErrorReporter.class);
        ListAppender<ILoggingEvent> log = new ListAppender<>();
        log.start();
        logger.addAppender(log);
        try {
            int code = StartupErrorReporter.report(error, new LibraryMetrics(registry));

            assertEquals(StartupErrorReporter.EXIT_CODE, code);
        } finally {
            logger.detachAppender(log);
        }

        assertEquals(1, registry.get("application.errors").tag("type", "configuration").counter().count());
        assertEquals(Level.ERROR, log.list.get(0).getLevel());
        assertTrue(log.list.get(0).getFormattedMessage().contains("max.books.per.reader"));
    }
}
