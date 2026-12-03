package util;

import model.Session;
import model.Usuario;
import org.junit.After;
import org.junit.Test;

import static org.junit.Assert.*;

public class RbacUtilTest {

    @After
    public void tearDown() {
        Session.getInstance().setUsuarioActivo(null);
    }

    @Test
    public void testPermisosPorRolAdminEditorYLector() {
        Usuario admin = new Usuario(1, "Admin", "admin@finandes.pe", "ADMIN");
        Session.getInstance().setUsuarioActivo(admin);
        assertTrue(RbacUtil.esAdmin());
        assertTrue(RbacUtil.puedeEditar());
        assertTrue(RbacUtil.puedeAdministrar());

        Usuario editor = new Usuario(2, "Editor", "editor@finandes.pe", "EDITOR");
        Session.getInstance().setUsuarioActivo(editor);
        assertFalse(RbacUtil.esAdmin());
        assertTrue(RbacUtil.puedeEditar());
        assertFalse(RbacUtil.puedeAdministrar());

        Usuario lector = new Usuario(3, "Lector", "lector@finandes.pe", "LECTOR");
        Session.getInstance().setUsuarioActivo(lector);
        assertFalse(RbacUtil.esAdmin());
        assertFalse(RbacUtil.puedeEditar());
        assertFalse(RbacUtil.puedeAdministrar());

        Usuario propietario = new Usuario(4, "Propietario", "owner@finandes.pe", "USER");
        Session.getInstance().setUsuarioActivo(propietario);
        assertTrue(RbacUtil.puedeEditar());
        assertTrue(RbacUtil.puedeAdministrar());
    }

    @Test
    public void testSinSesionBloqueaTodo() {
        Session.getInstance().setUsuarioActivo(null);
        assertFalse(RbacUtil.esAdmin());
        assertFalse(RbacUtil.puedeEditar());
        assertFalse(RbacUtil.puedeAdministrar());
        assertEquals("LECTOR", RbacUtil.getRolActivo());
    }
}
