package dao;

import model.Usuario;
import model.UsuarioCompartido;
import model.UsuariosResumen;
import util.AppLogger;
import util.PasswordUtil;
import util.XmlUtil;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

public class UsuarioDAO implements IUsuarioDAO {
    
    public Usuario obtenerUsuario(int id) {
        Usuario usuario = null;
        String sql = "{CALL CG_ObtenerDatosUsuarioPorId_SP(?)}";
        
        try (
            Connection conn = ConexionDB.getConnection();
            PreparedStatement stmt = conn.prepareCall(sql)
        ) {
            stmt.setInt(1, id);
            
            ResultSet rs = stmt.executeQuery();
            
            if (rs.next()) {
                usuario = new Usuario();
                usuario.setId(rs.getInt("id"));
                usuario.setNombre(rs.getString("nombre"));
                try { usuario.setApellidos(rs.getString("apellidos")); } catch (Exception ignored) {}
                usuario.setEmail(rs.getString("email"));
                usuario.setRol(rs.getString("rol"));
            }

        } catch (Exception e) {
            AppLogger.error("Error en UsuarioDAO.obtenerUsuario", e);
        }
         
         return usuario;
    }

    public List<UsuarioCompartido> listarUsuariosCompartidos(int idUsuarioOwner) {
        List<UsuarioCompartido> lista = new ArrayList<>();
        String sql = "{CALL CG_ListaUsuariosCompartidos_SP(?)}";

        try (Connection conn = ConexionDB.getConnection();
             PreparedStatement stmt = conn.prepareCall(sql)) {

            stmt.setInt(1, idUsuarioOwner);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    UsuarioCompartido uc = new UsuarioCompartido();
                    uc.setId(rs.getInt("idCompartido"));
                    uc.setUsuarioOwnerId(rs.getInt("idUsuarioOwner"));
                    uc.setUsuarioInvitadoId(rs.getInt("idUsuarioInvitado"));
                    uc.setPermiso(rs.getString("permiso"));
                    uc.setNombreInvitado(rs.getString("nombreInvitado"));
                    uc.setEmailInvitado(rs.getString("emailInvitado"));
                    
                    // We map the database active/pending calculation to this local field
                    uc.setEstado(rs.getString("estado"));
                    lista.add(uc);
                }
            }
        } catch (Exception e) {
            AppLogger.error("Error en UsuarioDAO.listarUsuariosCompartidos", e);
        }
        return lista;
    }

    public String invitarUsuario(UsuarioCompartido uc) {
        String sql = "{CALL CG_GuardaInvitacionUsuario_SP(?)}";

        try (Connection conn = ConexionDB.getConnection();
             PreparedStatement stmt = conn.prepareCall(sql)) {

            String xml = XmlUtil.convertirAXml(uc);
            stmt.setString(1, xml);

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("cMsje");
                }
            }
        } catch (Exception e) {
            AppLogger.error("Error en UsuarioDAO.invitarUsuario", e);
        }
        return "No se recibió respuesta del registro de invitación.";
    }

    public String actualizarPermiso(int idCompartido, String permiso) {
        String sql = "{CALL CG_ActualizaPermisoUsuario_SP(?, ?)}";

        try (Connection conn = ConexionDB.getConnection();
             PreparedStatement stmt = conn.prepareCall(sql)) {

            stmt.setInt(1, idCompartido);
            stmt.setString(2, permiso);

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("cMsje");
                }
            }
        } catch (Exception e) {
            AppLogger.error("Error en UsuarioDAO.actualizarPermiso", e);
        }
        return "No se recibió respuesta de la actualización de permiso.";
    }

    public String revocarAcceso(int idCompartido) {
        String sql = "{CALL CG_EliminarUsuarioCompartido_SP(?)}";

        try (Connection conn = ConexionDB.getConnection();
             PreparedStatement stmt = conn.prepareCall(sql)) {

            stmt.setInt(1, idCompartido);

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("cMsje");
                }
            }
        } catch (Exception e) {
            AppLogger.error("Error en UsuarioDAO.revocarAcceso", e);
        }
        return "No se recibió respuesta de la revocación de acceso.";
    }

    public UsuariosResumen obtenerResumen(int idUsuarioOwner) {
        UsuariosResumen r = new UsuariosResumen();
        String sql = "{CALL CG_ObtenerResumenUsuarios_SP(?)}";

        try (Connection conn = ConexionDB.getConnection();
             PreparedStatement stmt = conn.prepareCall(sql)) {

            stmt.setInt(1, idUsuarioOwner);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    r.setAsientosUsados(rs.getInt("asientosUsados"));
                    r.setAsientosTotales(rs.getInt("asientosTotales"));
                    r.setUltimaSincronizacion(rs.getString("ultimaSincronizacion"));
                    r.setMfaActivoStatus(rs.getString("mfaActivoStatus"));
                }
            }
        } catch (Exception e) {
            AppLogger.error("Error en UsuarioDAO.obtenerResumen", e);
        }
        return r;
    }

    public Usuario validarLogin(String email, String password) throws Exception {
        try (
            Connection conn = ConexionDB.getConnection();
            PreparedStatement stmt = conn.prepareCall("{CALL CG_ObtenerCredencialLogin_SP(?)}")
        ) {
            stmt.setString(1, email);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    String storedPassword = rs.getString("password");
                    if (PasswordUtil.isHashedFormat(storedPassword)) {
                        if (!PasswordUtil.verifyPassword(password, storedPassword)) {
                            throw new Exception("La contraseña ingresada es incorrecta.");
                        }
                        Usuario usuario = new Usuario();
                        usuario.setId(rs.getInt("id"));
                        usuario.setNombre(rs.getString("nombre"));
                        try { usuario.setApellidos(rs.getString("apellidos")); } catch (Exception ignored) {}
                        usuario.setEmail(rs.getString("email"));
                        usuario.setRol(rs.getString("rol"));
                        registrarAuditoriaLogin(conn, usuario.getId());
                        return usuario;
                    }
                }
            }
        } catch (java.sql.SQLException ex) {
            // Si el SP de hashing aún no está desplegado en BD, se usa el SP clásico como respaldo.
            if (!isMissingStoredProcedure(ex)) {
                throw ex;
            }
        }

        return validarLoginLegacy(email, password);
    }

    private Usuario validarLoginLegacy(String email, String password) throws Exception {
        Usuario usuario = null;
        String sql = "{CALL CG_ValidarLogin_SP(?, ?)}";

        try (
            Connection conn = ConexionDB.getConnection();
            PreparedStatement stmt = conn.prepareCall(sql)
        ) {
            stmt.setString(1, email);
            stmt.setString(2, password);

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    usuario = new Usuario();
                    usuario.setId(rs.getInt("id"));
                    usuario.setNombre(rs.getString("nombre"));
                    try { usuario.setApellidos(rs.getString("apellidos")); } catch (Exception ignored) {}
                    usuario.setEmail(rs.getString("email"));
                    usuario.setRol(rs.getString("rol"));
                }
            }
        }
        return usuario;
    }

    private void registrarAuditoriaLogin(Connection conn, int idUsuario) {
        try (PreparedStatement logStmt = conn.prepareCall("{CALL CG_RegistrarLogLogin_SP(?)}")) {
            logStmt.setInt(1, idUsuario);
            logStmt.execute();
        } catch (Exception ex) {
            AppLogger.warn("No se pudo registrar auditoría de login PBKDF2: " + ex.getMessage());
        }
    }

    private boolean isMissingStoredProcedure(java.sql.SQLException ex) {
        return ex != null && (ex.getErrorCode() == 2812 || (ex.getMessage() != null && ex.getMessage().contains("Could not find stored procedure")));
    }

    private boolean supportsPbkdf2Hashing(Connection conn) {
        try (PreparedStatement ps = conn.prepareStatement("SELECT OBJECT_ID('dbo.CG_ObtenerCredencialLogin_SP', 'P')");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() && rs.getObject(1) != null;
        } catch (Exception ex) {
            return false;
        }
    }

    public String registrarUsuario(String nombre, String email, String password) throws Exception {
        return registrarUsuario(nombre, null, email, password);
    }

    public String registrarUsuario(String nombre, String apellidos, String email, String password) throws Exception {
        String sql = "{CALL CG_RegistrarUsuario_SP(?, ?, ?, ?)}";

        try (
            Connection conn = ConexionDB.getConnection();
            PreparedStatement stmt = conn.prepareCall(sql)
        ) {
            String passwordToStore = supportsPbkdf2Hashing(conn)
                ? PasswordUtil.hashPassword(password)
                : password;

            stmt.setString(1, nombre);
            stmt.setString(2, email);
            stmt.setString(3, passwordToStore);
            stmt.setString(4, apellidos);

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("cMsje");
                }
            }
        }
        return "No se recibió respuesta del registro de usuario.";
    }
}