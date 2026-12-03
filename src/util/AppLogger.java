package util;

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.logging.ConsoleHandler;
import java.util.logging.FileHandler;
import java.util.logging.Formatter;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

/**
 * Registrador centralizado de eventos, errores y métricas de rendimiento/memoria.
 */
public final class AppLogger {

    private static final String LOGGER_NAME = "FinandesLogger";
    private static final String LOG_DIR = "logs";
    private static final String LOG_FILE = LOG_DIR + File.separator + "finandes.log";

    private static final Logger LOGGER = Logger.getLogger(LOGGER_NAME);
    private static volatile boolean initialized = false;

    private AppLogger() {
    }

    private static synchronized void ensureInitialized() {
        if (initialized) {
            return;
        }
        LOGGER.setUseParentHandlers(false);
        LOGGER.setLevel(Level.ALL);

        Formatter formatter = new Formatter() {
            private final SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS");

            @Override
            public String format(LogRecord record) {
                StringBuilder sb = new StringBuilder();
                sb.append('[').append(sdf.format(new Date(record.getMillis()))).append("] ");
                sb.append('[').append(record.getLevel().getName()).append("] ");
                sb.append(formatMessage(record)).append(System.lineSeparator());
                if (record.getThrown() != null) {
                    StringWriter sw = new StringWriter();
                    record.getThrown().printStackTrace(new PrintWriter(sw));
                    sb.append(sw);
                }
                return sb.toString();
            }
        };

        ConsoleHandler consoleHandler = new ConsoleHandler();
        consoleHandler.setLevel(Level.INFO);
        consoleHandler.setFormatter(formatter);
        LOGGER.addHandler(consoleHandler);

        try {
            File dir = new File(LOG_DIR);
            if (!dir.exists()) {
                dir.mkdirs();
            }
            Handler fileHandler = new FileHandler(LOG_FILE, true);
            fileHandler.setEncoding("UTF-8");
            fileHandler.setLevel(Level.ALL);
            fileHandler.setFormatter(formatter);
            LOGGER.addHandler(fileHandler);
        } catch (IOException | SecurityException ignored) {
            // Fallback a consola si el directorio no tiene permisos de escritura.
        }

        initialized = true;
    }

    public static void info(String message) {
        ensureInitialized();
        LOGGER.log(Level.INFO, message);
    }

    public static void warn(String message) {
        ensureInitialized();
        LOGGER.log(Level.WARNING, message);
    }

    public static void error(String message, Throwable throwable) {
        ensureInitialized();
        LOGGER.log(Level.SEVERE, message, throwable);
    }

    /**
     * Registra duración de una operación en milisegundos junto al consumo actual de heap JVM.
     */
    public static void metric(String operation, long elapsedNanos) {
        ensureInitialized();
        double ms = elapsedNanos / 1_000_000.0;
        Runtime rt = Runtime.getRuntime();
        double usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024.0 * 1024.0);
        double maxMb = rt.maxMemory() / (1024.0 * 1024.0);
        String msg = String.format(
            java.util.Locale.US,
            "[METRIC] %s | tiempo=%.2f ms (%.3f s) | heap=%.1f/%.1f MB",
            operation, ms, ms / 1000.0, usedMb, maxMb
        );
        LOGGER.log(Level.INFO, msg);
    }

    public static String getLogFilePath() {
        return new File(LOG_FILE).getAbsolutePath();
    }
}
