package util;

import org.junit.Test;
import util.VersionUtil.UpdateStatus;
import util.VersionUtil.VersionManifest;

import static org.junit.Assert.*;

public class VersionUtilTest {

    @Test
    public void testComparacionSemanticaDeVersiones() {
        assertTrue(VersionUtil.compareVersions("1.2.10", "1.2.2") > 0);
        assertEquals(0, VersionUtil.compareVersions("v1.0.0-APF3", "1.0.0"));
        assertTrue(VersionUtil.compareVersions("1.0.0", "1.1.0") < 0);
    }

    @Test
    public void testParseoYEvaluacionActualizacionUrgenteYOpcional() {
        String jsonUrgente = "{"
            + "\"latestVersion\":\"1.2.0\","
            + "\"minSupportedVersion\":\"1.1.0\","
            + "\"urgent\":true,"
            + "\"downloadUrl\":\"https://github.com/JohannMeza/control-gastos/releases/download/v1.2.0/ControlGastos.jar\","
            + "\"notes\":\"Parche de seguridad crítico\""
            + "}";

        VersionManifest manifest = VersionUtil.parseManifest(jsonUrgente);
        assertNotNull(manifest);
        assertEquals("1.2.0", manifest.getLatestVersion());
        assertTrue(manifest.isUrgent());
        assertEquals(UpdateStatus.URGENT, VersionUtil.evaluate("1.0.0", manifest));
        assertEquals(UpdateStatus.UP_TO_DATE, VersionUtil.evaluate("1.2.0", manifest));

        String jsonOpcional = "{"
            + "\"latestVersion\":\"1.1.0\","
            + "\"minSupportedVersion\":\"1.0.0\","
            + "\"urgent\":false,"
            + "\"downloadUrl\":\"https://github.com/JohannMeza/control-gastos/releases/download/v1.1.0/ControlGastos.jar\","
            + "\"notes\":\"Mejora visual menor\""
            + "}";

        VersionManifest opcional = VersionUtil.parseManifest(jsonOpcional);
        assertEquals(UpdateStatus.OPTIONAL, VersionUtil.evaluate("1.0.0", opcional));
        // Si está por debajo de minSupportedVersion, fuerza actualización urgente aunque urgent=false
        VersionManifest minVersionForzada = new VersionManifest("1.2.0", "1.1.0", false, "https://github.com/JohannMeza/control-gastos/releases/latest", "");
        assertEquals(UpdateStatus.URGENT, VersionUtil.evaluate("1.0.0", minVersionForzada));
    }

    @Test
    public void testValidaOrigenConfiableGitHub() {
        assertTrue(VersionUtil.isTrustedDownloadUrl("https://github.com/JohannMeza/control-gastos/releases/download/v1.0/ControlGastos.jar"));
        assertTrue(VersionUtil.isTrustedDownloadUrl("https://objects.githubusercontent.com/some/asset.jar"));
        assertFalse(VersionUtil.isTrustedDownloadUrl("http://malicioso.ejemplo.com/evil.jar"));
    }
}
