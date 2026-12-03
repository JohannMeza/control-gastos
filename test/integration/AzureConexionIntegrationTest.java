package integration;

import dao.ConexionDB;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import org.junit.Assume;
import org.junit.Test;
import util.AppLogger;

import static org.junit.Assert.*;

/**
 * Prueba de integración en vivo contra Microsoft Azure SQL Database.
 * Se ejecuta cuando están configuradas las variables de entorno DB_URL/AZURE_DB_URL apuntando a Azure.
 */
public class AzureConexionIntegrationTest {

    private static boolean isAzureConfigured() {
        String url = System.getenv("DB_URL");
        if (url == null || url.trim().isEmpty()) {
            url = System.getenv("AZURE_DB_URL");
        }
        return url != null && url.toLowerCase().contains(".database.windows.net");
    }

    @Test
    public void testConexionTlsYEjecucionSpEnAzureSql() throws Exception {
        if (!isAzureConfigured()) {
            AppLogger.info("AzureConexionIntegrationTest omitida: variables DB_URL/AZURE_DB_URL no configuradas.");
        }
        Assume.assumeTrue(isAzureConfigured());

        long start = System.nanoTime();
        try (Connection conn = ConexionDB.getConnection()) {
            assertNotNull(conn);
            assertFalse(conn.isClosed());

            try (PreparedStatement ps = conn.prepareStatement("SELECT 1 AS ok");
                 ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                assertEquals(1, rs.getInt("ok"));
            }

            try (PreparedStatement sp = conn.prepareCall("{CALL CG_ListaCboCategorias_SP}");
                 ResultSet rs = sp.executeQuery()) {
                assertTrue("Debe retornar categorías registradas en Azure SQL", rs.next());
            }
        }
        long elapsedNanos = System.nanoTime() - start;
        AppLogger.metric("AzureConexionIntegrationTest.tlsYStoredProcedures", elapsedNanos);
        assertTrue("La latencia hacia Azure SQL debe ser menor a 5 segundos", elapsedNanos < 5_000_000_000L);
    }
}
