package logging;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.logging.FileHandler;
import java.util.logging.Formatter;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

public final class GameLogger {
    private static final Logger LOGGER = Logger.getLogger("edu.wordle");
    private static final DateTimeFormatter TIMESTAMP =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX");

    static {
        LOGGER.setUseParentHandlers(false);
        LOGGER.setLevel(Level.INFO);
        configureFileHandler();
    }

    private GameLogger() {
    }

    public static Logger getLogger() {
        return LOGGER;
    }

    private static void configureFileHandler() {
        if (!Boolean.parseBoolean(System.getProperty("wordle.logging.enabled", "true"))) {
            return;
        }
        try {
            Path logsDirectory = Path.of("logs");
            Files.createDirectories(logsDirectory);
            FileHandler handler = new FileHandler(
                    logsDirectory.resolve("game.log").toString(), true);
            handler.setLevel(Level.INFO);
            handler.setEncoding("UTF-8");
            handler.setFormatter(new Formatter() {
                @Override
                public String format(LogRecord record) {
                    String timestamp = ZonedDateTime.ofInstant(
                            record.getInstant(), ZoneId.systemDefault())
                            .format(TIMESTAMP);
                    return timestamp + " [" + record.getLevel().getName() + "] "
                            + record.getMessage() + System.lineSeparator();
                }
            });
            LOGGER.addHandler(handler);
        } catch (IOException exception) {
            LOGGER.log(Level.WARNING, "Не удалось настроить файл логов game.log", exception);
        }
    }
}
