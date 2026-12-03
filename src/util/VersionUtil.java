package util;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Utilidad pura para lectura de versión local, parseo de manifiesto GitHub y evaluación de actualizaciones.
 */
public final class VersionUtil {

    private static final String APP_PROPERTIES_PATH = "/config/app.properties";
    private static final String DEFAULT_VERSION = "1.0.0";
    private static final String DEFAULT_MANIFEST_URL =
        "https://github.com/JohannMeza/control-gastos/releases/latest/download/version.json";
    private static final String DEFAULT_FALLBACK_URL =
        "https://raw.githubusercontent.com/JohannMeza/control-gastos/production/version.json";

    public enum UpdateStatus {
        UP_TO_DATE,
        OPTIONAL,
        URGENT
    }

    public static final class VersionManifest {
        private final String latestVersion;
        private final String minSupportedVersion;
        private final boolean urgent;
        private final String downloadUrl;
        private final String notes;

        public VersionManifest(String latestVersion, String minSupportedVersion, boolean urgent, String downloadUrl, String notes) {
            this.latestVersion = latestVersion;
            this.minSupportedVersion = minSupportedVersion;
            this.urgent = urgent;
            this.downloadUrl = downloadUrl;
            this.notes = notes;
        }

        public String getLatestVersion() {
            return latestVersion;
        }

        public String getMinSupportedVersion() {
            return minSupportedVersion;
        }

        public boolean isUrgent() {
            return urgent;
        }

        public String getDownloadUrl() {
            return downloadUrl;
        }

        public String getNotes() {
            return notes;
        }
    }

    private VersionUtil() {
    }

    public static String getCurrentVersion() {
        Properties props = loadAppProperties();
        String v = props.getProperty("app.version");
        if (v != null && !v.trim().isEmpty()) {
            return v.trim();
        }
        Package pkg = VersionUtil.class.getPackage();
        if (pkg != null && pkg.getImplementationVersion() != null) {
            return pkg.getImplementationVersion().trim();
        }
        return DEFAULT_VERSION;
    }

    public static String getManifestUrl() {
        String custom = System.getProperty("finandes.update.url");
        if (custom != null && !custom.trim().isEmpty()) {
            return custom.trim();
        }
        Properties props = loadAppProperties();
        return props.getProperty("update.manifest.url", DEFAULT_MANIFEST_URL).trim();
    }

    public static String getFallbackManifestUrl() {
        Properties props = loadAppProperties();
        return props.getProperty("update.fallback.url", DEFAULT_FALLBACK_URL).trim();
    }

    private static Properties loadAppProperties() {
        Properties props = new Properties();
        try (InputStream in = VersionUtil.class.getResourceAsStream(APP_PROPERTIES_PATH)) {
            if (in != null) {
                props.load(in);
            }
        } catch (IOException ignored) {
        }
        return props;
    }

    /**
     * Compara dos versiones semánticas (ej. "1.2.10" vs "1.2.2").
     * Retorna > 0 si v1 > v2, < 0 si v1 < v2, y 0 si son equivalentes.
     */
    public static int compareVersions(String v1, String v2) {
        int[] a = parseVersionParts(v1);
        int[] b = parseVersionParts(v2);
        int len = Math.max(a.length, b.length);
        for (int i = 0; i < len; i++) {
            int numA = (i < a.length) ? a[i] : 0;
            int numB = (i < b.length) ? b[i] : 0;
            if (numA != numB) {
                return Integer.compare(numA, numB);
            }
        }
        return 0;
    }

    private static int[] parseVersionParts(String version) {
        if (version == null || version.trim().isEmpty()) {
            return new int[] { 0 };
        }
        String clean = version.trim().replaceFirst("^[vV]", "");
        int dashIdx = clean.indexOf('-');
        if (dashIdx > 0) {
            clean = clean.substring(0, dashIdx);
        }
        String[] tokens = clean.split("\\.");
        int[] nums = new int[tokens.length];
        for (int i = 0; i < tokens.length; i++) {
            String digits = tokens[i].replaceAll("[^0-9]", "");
            nums[i] = digits.isEmpty() ? 0 : Integer.parseInt(digits);
        }
        return nums;
    }

    public static VersionManifest parseManifest(String json) {
        if (json == null || json.trim().isEmpty()) {
            return null;
        }
        String latest = extractJsonString(json, "latestVersion");
        if (latest == null || latest.isEmpty()) {
            return null;
        }
        String minSupported = extractJsonString(json, "minSupportedVersion");
        if (minSupported == null || minSupported.isEmpty()) {
            minSupported = latest;
        }
        boolean urgent = extractJsonBoolean(json, "urgent");
        String downloadUrl = extractJsonString(json, "downloadUrl");
        String notes = extractJsonString(json, "notes");
        return new VersionManifest(latest, minSupported, urgent, downloadUrl, notes != null ? notes : "");
    }

    public static UpdateStatus evaluate(String currentVersion, VersionManifest manifest) {
        if (manifest == null) {
            return UpdateStatus.UP_TO_DATE;
        }
        boolean belowMinimum = compareVersions(currentVersion, manifest.getMinSupportedVersion()) < 0;
        boolean hasNewer = compareVersions(manifest.getLatestVersion(), currentVersion) > 0;

        if (belowMinimum || (hasNewer && manifest.isUrgent())) {
            return UpdateStatus.URGENT;
        }
        if (hasNewer) {
            return UpdateStatus.OPTIONAL;
        }
        return UpdateStatus.UP_TO_DATE;
    }

    public static boolean isTrustedDownloadUrl(String url) {
        if (url == null) {
            return false;
        }
        String lower = url.trim().toLowerCase();
        return lower.startsWith("https://github.com/")
            || lower.startsWith("https://objects.githubusercontent.com/")
            || lower.startsWith("https://release-assets.githubusercontent.com/");
    }

    private static String extractJsonString(String json, String key) {
        Pattern p = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"");
        Matcher m = p.matcher(json);
        if (!m.find()) {
            return null;
        }
        return m.group(1)
            .replace("\\\"", "\"")
            .replace("\\\\", "\\")
            .replace("\\n", "\n")
            .replace("\\r", "");
    }

    private static boolean extractJsonBoolean(String json, String key) {
        Pattern p = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*(true|false)", Pattern.CASE_INSENSITIVE);
        Matcher m = p.matcher(json);
        return m.find() && Boolean.parseBoolean(m.group(1));
    }
}
