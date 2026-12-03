package dao;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.Test;

import static org.junit.Assert.*;

public class ConexionDBTest {

    @Test
    public void testNormalizeUrlAgregaTlsParaAzure() {
        String raw = "jdbc:sqlserver://finandes-srv.database.windows.net:1433;databaseName=ControlGastos";
        String normalized = ConexionDB.normalizeUrl(raw);

        assertTrue(normalized.contains("encrypt=true"));
        assertTrue(normalized.contains("trustServerCertificate=false"));
        assertTrue(normalized.contains("loginTimeout=15"));
    }

    @Test
    public void testNormalizeUrlRespetaConfiguracionLocal() {
        String raw = "jdbc:sqlserver://localhost:1433;databaseName=ControlGastos;encrypt=false";
        assertEquals(raw, ConexionDB.normalizeUrl(raw));
    }

    @Test
    public void testResolveConfigDesdeArchivoExterno() throws Exception {
        Path tempConfig = Files.createTempFile("finandes-db-test", ".properties");
        String prevProp = System.getProperty("finandes.db.config");
        try {
            String content = ""
                + "db.url=jdbc:sqlserver://utp-test.database.windows.net:1433;databaseName=ControlGastos\n"
                + "db.user=azure_reader\n"
                + "db.password=SecretoTest123\n";
            Files.write(tempConfig, content.getBytes(StandardCharsets.UTF_8));
            System.setProperty("finandes.db.config", tempConfig.toAbsolutePath().toString());

            ConexionDB.DbConfig cfg = ConexionDB.resolveConfig();
            assertNotNull(cfg);
            if (!"ENV".equals(cfg.getSource())) {
                assertTrue(cfg.getSource().startsWith("FILE:"));
                assertTrue(cfg.isAzureTarget());
                assertTrue(cfg.getUrl().contains("encrypt=true"));
                assertEquals("azure_reader", cfg.getUser());
                String summary = ConexionDB.getTargetSummary(cfg);
                assertFalse(summary.contains("SecretoTest123"));
                assertTrue(summary.contains("Azure SQL (TLS)"));
            }
        } finally {
            if (prevProp == null) {
                System.clearProperty("finandes.db.config");
            } else {
                System.setProperty("finandes.db.config", prevProp);
            }
            Files.deleteIfExists(tempConfig);
        }
    }
}
