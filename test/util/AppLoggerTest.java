package util;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.junit.Test;

import static org.junit.Assert.*;

public class AppLoggerTest {

    @Test
    public void testRegistraMetricasYLogsEnArchivo() throws Exception {
        AppLogger.info("Prueba unitaria AppLogger iniciada");
        AppLogger.metric("OperacionPruebaJUnit", 25_000_000L);

        File logFile = new File(AppLogger.getLogFilePath());
        assertTrue("El archivo de log debe crearse en disco", logFile.exists());
        String content = new String(Files.readAllBytes(logFile.toPath()), StandardCharsets.UTF_8);
        assertTrue(content.contains("Prueba unitaria AppLogger iniciada"));
        assertTrue(content.contains("[METRIC] OperacionPruebaJUnit"));
    }
}
