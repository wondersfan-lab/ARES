package com.uniajc.dao;

import com.uniajc.config.ConexionPostgresDatabase;
import com.uniajc.modelo.Usuario;
import org.mindrot.jbcrypt.BCrypt;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class UsuarioDAO implements BaseDAO<Usuario> {

    private static final String SCHEMA = "ares.";
    private static final String COLUMNAS = "id_usuario, nombre, telefono, email, usuario, contrasena_hash, rol, activo";

    @Override
    public boolean insertar(Usuario u) {
        String sql = "INSERT INTO " + SCHEMA + "usuario (nombre, telefono, email, usuario, contrasena_hash, rol, activo) "
                   + "VALUES (?, ?, ?, ?, ?, ?, ?) RETURNING id_usuario";
        try (Connection conn = ConexionPostgresDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            String hash = asegurarHashBcrypt(u.getContrasenaHash());
            u.setContrasenaHash(hash);

            ps.setString(1, u.getNombre());
            ps.setString(2, u.getTelefono());
            ps.setString(3, u.getEmail());
            ps.setString(4, u.getLogin());
            ps.setString(5, hash);
            ps.setString(6, u.getRol());
            ps.setBoolean(7, u.isActivo());

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    u.setId(rs.getInt("id_usuario"));
                    return true;
                }
            }
            return false;
        } catch (SQLException e) {
            throw traducirErrorSql(e, "No se pudo insertar el usuario.");
        }
    }

    @Override
    public boolean actualizar(Usuario u) {
        boolean cambiarClave = u.getContrasenaHash() != null && !u.getContrasenaHash().isBlank();
        String sql = cambiarClave
                ? "UPDATE " + SCHEMA + "usuario SET nombre = ?, telefono = ?, email = ?, usuario = ?, "
                  + "contrasena_hash = ?, rol = ?, activo = ? WHERE id_usuario = ?"
                : "UPDATE " + SCHEMA + "usuario SET nombre = ?, telefono = ?, email = ?, usuario = ?, "
                  + "rol = ?, activo = ? WHERE id_usuario = ?";

        try (Connection conn = ConexionPostgresDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, u.getNombre());
            ps.setString(2, u.getTelefono());
            ps.setString(3, u.getEmail());
            ps.setString(4, u.getLogin());

            if (cambiarClave) {
                String hash = asegurarHashBcrypt(u.getContrasenaHash());
                u.setContrasenaHash(hash);
                ps.setString(5, hash);
                ps.setString(6, u.getRol());
                ps.setBoolean(7, u.isActivo());
                ps.setInt(8, u.getId());
            } else {
                ps.setString(5, u.getRol());
                ps.setBoolean(6, u.isActivo());
                ps.setInt(7, u.getId());
            }

            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw traducirErrorSql(e, "No se pudo actualizar el usuario.");
        }
    }

    @Override
    public boolean eliminar(int id) {
        return desactivar(id);
    }

    public boolean desactivar(int id) {
        return cambiarEstadoActivo(id, false);
    }

    public boolean cambiarEstadoActivo(int id, boolean activo) {
        String sql = "UPDATE " + SCHEMA + "usuario SET activo = ? WHERE id_usuario = ?";
        try (Connection conn = ConexionPostgresDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setBoolean(1, activo);
            ps.setInt(2, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new RuntimeException("Error al cambiar estado del usuario: " + e.getMessage(), e);
        }
    }

    @Override
    public Usuario buscarPorId(int id) {
        String sql = "SELECT " + COLUMNAS + " FROM " + SCHEMA + "usuario WHERE id_usuario = ?";
        try (Connection conn = ConexionPostgresDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapearUsuario(rs);
                }
            }
            return null;
        } catch (SQLException e) {
            throw new RuntimeException("Error al buscar usuario: " + e.getMessage(), e);
        }
    }

    @Override
    public List<Usuario> listarTodos() {
        String sql = "SELECT " + COLUMNAS + " FROM " + SCHEMA + "usuario ORDER BY id_usuario ASC";
        List<Usuario> lista = new ArrayList<>();
        try (Connection conn = ConexionPostgresDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                lista.add(mapearUsuario(rs));
            }
            return lista;
        } catch (SQLException e) {
            throw new RuntimeException("Error al listar usuarios: " + e.getMessage(), e);
        }
    }

    public Usuario autenticar(String login, String contrasenaDigitada) {
        if (login == null || login.isBlank() || contrasenaDigitada == null || contrasenaDigitada.isEmpty()) {
            return null;
        }
        String sql = "SELECT " + COLUMNAS + " FROM " + SCHEMA + "usuario WHERE usuario = ? AND activo = TRUE";
        try (Connection conn = ConexionPostgresDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, login);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Usuario u = mapearUsuario(rs);
                    if (verificarContrasena(contrasenaDigitada, u.getContrasenaHash())) {
                        return u;
                    }
                }
            }
            return null;
        } catch (SQLException e) {
            throw new RuntimeException("Error al autenticar usuario: " + e.getMessage(), e);
        }
    }

    public static String generarHash(String contrasenaPlana) {
        if (contrasenaPlana == null || contrasenaPlana.isBlank()) {
            throw new IllegalArgumentException("La contraseña no puede estar vacía");
        }
        return BCrypt.hashpw(contrasenaPlana, BCrypt.gensalt(10));
    }

    public static boolean verificarContrasena(String contrasenaDigitada, String hashAlmacenado) {
        if (contrasenaDigitada == null || hashAlmacenado == null || hashAlmacenado.isBlank()) {
            return false;
        }
        try {
            return BCrypt.checkpw(contrasenaDigitada, hashAlmacenado);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private String asegurarHashBcrypt(String valor) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException("La contraseña no puede estar vacía");
        }
        if (valor.startsWith("$2a$") || valor.startsWith("$2b$") || valor.startsWith("$2y$")) {
            return valor;
        }
        return generarHash(valor);
    }

    private Usuario mapearUsuario(ResultSet rs) throws SQLException {
        Usuario u = new Usuario();
        u.setId(rs.getInt("id_usuario"));
        u.setNombre(rs.getString("nombre"));
        u.setTelefono(rs.getString("telefono"));
        u.setEmail(rs.getString("email"));
        u.setLogin(rs.getString("usuario"));
        u.setContrasenaHash(rs.getString("contrasena_hash"));
        u.setRol(rs.getString("rol"));
        u.setActivo(rs.getBoolean("activo"));
        return u;
    }

    private RuntimeException traducirErrorSql(SQLException e, String mensajeDefault) {
        if ("23505".equals(e.getSQLState())) {
            String msg = e.getMessage() != null ? e.getMessage().toLowerCase() : "";
            if (msg.contains("email")) {
                return new IllegalStateException("Ese correo electrónico ya está registrado.", e);
            }
            return new IllegalStateException("Ese usuario (login) ya está registrado.", e);
        }
        return new RuntimeException(mensajeDefault, e);
    }
}
