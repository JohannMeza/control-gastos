package util;

import org.junit.Test;

import static org.junit.Assert.*;

public class PasswordUtilTest {

    @Test
    public void testHashYVerificacionCorrectaConSalting() {
        String hash1 = PasswordUtil.hashPassword("ClaveSegura2026!");
        String hash2 = PasswordUtil.hashPassword("ClaveSegura2026!");

        assertTrue(PasswordUtil.isHashedFormat(hash1));
        assertFalse("El salt aleatorio debe producir hashes distintos", hash1.equals(hash2));
        assertTrue(PasswordUtil.verifyPassword("ClaveSegura2026!", hash1));
        assertTrue(PasswordUtil.verifyPassword("ClaveSegura2026!", hash2));
        assertFalse(PasswordUtil.verifyPassword("OtraClave", hash1));
    }

    @Test
    public void testRechazaHashesMalformados() {
        assertFalse(PasswordUtil.verifyPassword("1234", null));
        assertFalse(PasswordUtil.verifyPassword("1234", "texto-plano"));
        assertFalse(PasswordUtil.verifyPassword("1234", "PBKDF2$invalido$salt"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void testHashRechazaVacio() {
        PasswordUtil.hashPassword("");
    }
}
