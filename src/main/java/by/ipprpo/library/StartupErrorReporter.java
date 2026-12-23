package by.ipprpo.library;

import by.ipprpo.library.config.ConfigurationException;
import by.ipprpo.library.metrics.ErrorType;
import by.ipprpo.library.metrics.LibraryMetrics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Регистрирует ошибку конфигурации в журнале и метриках. */
public final class StartupErrorReporter {
    public static final int EXIT_CODE = 2;

    private static final Logger logger = LoggerFactory.getLogger(StartupErrorReporter.class);

    private StartupErrorReporter() {
    }

    /** @return код завершения приложения */
    public static int report(ConfigurationException error, LibraryMetrics metrics) {
        metrics.recordError(ErrorType.CONFIGURATION);
        logger.error("Конфигурация отклонена: {}", error.getMessage());
        return EXIT_CODE;
    }
}
