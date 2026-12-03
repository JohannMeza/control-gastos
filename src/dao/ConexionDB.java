package dao;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;
import util.AppLogger;

/**
 * Proveedor centralizado de conexiones JDBC para SQL Server / Azure SQL Database.
 * Prioridad de configuración:
 * 1. Variables de entorno (DB_URL/AZURE_DB_URL, DB_USER/AZURE_DB_USER, DB_PASSWORD/AZURE_DB_PASSWORD)
 * 2. Archivo externo de propiedades (-Dfinandes.db.config, config/db.local.properties, db.properties o ~/.finandes/db.properties)
 * 3. Fallback local de desarrollo (localhost:1433)
 */
public class ConexionDB {

    private static final String DEFAULT_LOCAL_URL = "jdbc:sqlserver://localhost:1433;databaseName=ControlGastos;encrypt=false;loginTimeout=15;";
    private static final String DEFAULT_LOCAL_USER = "admin";
    private static final String DEFAULT_LOCAL_PASSWORD = "1234";

    private static final int MAX_RETRIES = 3;
    private static final long RETRY_DELAY_MS = 500L;

    public static final class DbConfig {
        private final String url;
        private final String user;
        private final String password;
        private final String source;

        public DbConfig(String url, String user, String password, String source) {
            this.url = url;
            this.user = user;
            this.password = password;
            this.source = source;
        }

        public String getUrl() {
            return url;
        }

        public String getUser() {
            return user;
        }

        public String getPassword() {
            return password;
        }

        public String getSource() {
            return source;
        }

        public boolean isAzureTarget() {
            return url != null && url.toLowerCase().contains(".database.windows.net");
        }
    }

    public static Connection getConnection() throws SQLException {
        DbConfig cfg = resolveConfig();
        long start = System.nanoTime();
        SQLException lastException = null;

        for (int attempt = 1; attempt <= MAX_RETRIES; attempt++) {
            try {
                Connection conn = DriverManager.getConnection(cfg.getUrl(), cfg.getUser(), cfg.getPassword());
                if (attempt > 1) {
                    AppLogger.info("Conexión JDBC recuperada en intento " + attempt + " (" + getTargetSummary(cfg) + ")");
                }
                AppLogger.metric("ConexionDB.getConnection[" + cfg.getSource() + "]", System.nanoTime() - start);
                return conn;
            } catch (SQLException ex) {
                lastException = ex;
                boolean transientError = isTransientSqlException(ex);
                AppLogger.warn(
                    "Fallo de conexión JDBC (intento " + attempt + "/" + MAX_RETRIES + ", " +
                    getTargetSummary(cfg) + "): SQLState=" + ex.getSQLState() + " - " + ex.getMessage()
                );
                if (!transientError || attempt == MAX_RETRIES) {
                    break;
                }
                try {
                    Thread.sleep(RETRY_DELAY_MS * attempt);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }

        AppLogger.error("No se pudo establecer conexión con la base de datos (" + getTargetSummary(cfg) + ")", lastException);
        throw lastException;
    }

    public static boolean testConnection() {
        try (Connection conn = getConnection()) {
            return conn != null && !conn.isClosed();
        } catch (SQLException ex) {
            return false;
        }
    }

    public static String getActiveTargetSummary() {
        return getTargetSummary(resolveConfig());
    }

    static String getTargetSummary(DbConfig cfg) {
        String url = cfg.getUrl();
        String host = "desconocido";
        if (url != null) {
            String stripped = url.replaceFirst("(?i)^jdbc:sqlserver://", "");
            int sep = stripped.indexOf(';');
            host = (sep >= 0) ? stripped.substring(0, sep) : stripped;
        }
        String mode = cfg.isAzureTarget() ? "Azure SQL (TLS)" : "SQL Server Local";
        return mode + " @ " + host + " [origen=" + cfg.getSource() + "]";
    }

    static DbConfig resolveConfig() {
        String envUrl = firstNonBlank(System.getenv("DB_URL"), System.getenv("AZURE_DB_URL"));
        String envUser = firstNonBlank(System.getenv("DB_USER"), System.getenv("AZURE_DB_USER"));
        String envPass = firstNonBlank(System.getenv("DB_PASSWORD"), System.getenv("AZURE_DB_PASSWORD"));

        if (isNotBlank(envUrl) && isNotBlank(envUser) && envPass != null) {
            return new DbConfig(normalizeUrl(envUrl), envUser.trim(), envPass, "ENV");
        }

        String[] candidates = new String[] {
            System.getProperty("finandes.db.config"),
            "config" + File.separator + "db.local.properties",
            "db.properties",
            System.getProperty("user.home") + File.separator + ".finandes" + File.separator + "db.properties"
        };

        for (String candidate : candidates) {
            if (!isNotBlank(candidate)) {
                continue;
            }
            File file = new File(candidate);
            if (file.isFile() && file.canRead()) {
                Properties props = new Properties();
                try (InputStream in = new FileInputStream(file)) {
                    props.load(in);
                    String pUrl = props.getProperty("db.url");
                    String pUser = props.getProperty("db.user");
                    String pPass = props.getProperty("db.password");
                    if (isNotBlank(pUrl) && isNotBlank(pUser) && pPass != null) {
                        return new DbConfig(normalizeUrl(pUrl), pUser.trim(), pPass, "FILE:" + file.getName());
                    }
                } catch (IOException ex) {
                    AppLogger.warn("No se pudo leer archivo de configuración DB " + candidate + ": " + ex.getMessage());
                }
            }
        }

        return new DbConfig(DEFAULT_LOCAL_URL, DEFAULT_LOCAL_USER, DEFAULT_LOCAL_PASSWORD, "LOCAL_FALLBACK");
    }

    static String normalizeUrl(String rawUrl) {
        String url = rawUrl.trim();
        if (url.toLowerCase().contains(".database.windows.net")) {
            if (!url.toLowerCase().contains("encrypt=")) {
                url = appendParam(url, "encrypt=true");
            }
            if (!url.toLowerCase().contains("trustservercertificate=")) {
                url = appendParam(url, "trustServerCertificate=false");
            }
            if (!url.toLowerCase().contains("logintimeout=")) {
                url = appendParam(url, "loginTimeout=15");
            }
        }
        return url;
    }

    private static String appendParam(String url, String param) {
        return url.endsWith(";") ? url + param + ";" : url + ";" + param + ";";
    }

    private static boolean isTransientSqlException(SQLException ex) {
        if (ex == null) {
            return false;
        }
        String state = ex.getSQLState();
        int code = ex.getErrorCode();
        if (state != null && state.startsWith("08")) {
            return true;
        }
        // Códigos comunes transitorios de Azure SQL / red (timeout, throttling, failover)
        return code == 40613 || code == 40197 || code == 40501 || code == 10928 || code == 10929 || code == 0;
    }

    private static String firstNonBlank(String a, String b) {
        if (isNotBlank(a)) return a;
        if (isNotBlank(b)) return b;
        return null;
    }

    private static boolean isNotBlank(String s) {
        return s != null && !s.trim().isEmpty();
    }
}
