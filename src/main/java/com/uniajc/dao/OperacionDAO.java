package com.uniajc.dao;

import com.uniajc.config.ConexionPostgresDatabase;
import com.uniajc.modelo.Operacion;
import com.uniajc.modelo.Paquete;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

public class OperacionDAO implements BaseDAO<Operacion> {

    private static final String SCHEMA = "ares.";
    private static final String COLUMNAS =
            "id_operacion, id_transportadora, id_usuario, tipo, guia, fecha, hora, estado, "
          + "remitente, destinatario, telefono_destinatario, peso, costo, observaciones, "
          + "fecha_hora_entrega, nombre_receptor, documento_receptor, id_usuario_entrega";

    public record ResumenDashboard(
            int operacionesActivas,
            int totalOperaciones,
            int totalEnvios,
            int totalPaquetes,
            int transportadorasActivas,
            BigDecimal ingresosTotales
    ) {}

    public record IngresoPorTransportadora(
            String nombreTransportadora,
            int cantidadEnvios,
            BigDecimal ingresos
    ) {}

    @Override
    public boolean insertar(Operacion o) {
        String sql = "INSERT INTO " + SCHEMA + "operacion ("
                   + "id_transportadora, id_usuario, tipo, guia, fecha, hora, estado, "
                   + "remitente, destinatario, telefono_destinatario, peso, costo, observaciones, "
                   + "fecha_hora_entrega, nombre_receptor, documento_receptor, id_usuario_entrega"
                   + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id_operacion";
        try (Connection conn = ConexionPostgresDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            asignarParametros(ps, o);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    o.setId(rs.getInt("id_operacion"));
                    return true;
                }
            }
            return false;
        } catch (SQLException e) {
            throw new RuntimeException("Error al insertar operación: " + e.getMessage(), e);
        }
    }

    public boolean insertarConPaquetes(Operacion o, List<Paquete> paquetes) {
        String sqlOperacion = "INSERT INTO " + SCHEMA + "operacion ("
                + "id_transportadora, id_usuario, tipo, guia, fecha, hora, estado, "
                + "remitente, destinatario, telefono_destinatario, peso, costo, observaciones, "
                + "fecha_hora_entrega, nombre_receptor, documento_receptor, id_usuario_entrega"
                + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id_operacion";
        String sqlPaquete = "INSERT INTO " + SCHEMA + "paquete (id_operacion, nombre_producto, descripcion, cantidad) "
                + "VALUES (?, ?, ?, ?) RETURNING id_paquete";

        try (Connection conn = ConexionPostgresDatabase.getConnection()) {
            boolean autoCommitOriginal = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement psOp = conn.prepareStatement(sqlOperacion)) {
                    asignarParametros(psOp, o);
                    try (ResultSet rs = psOp.executeQuery()) {
                        if (!rs.next()) {
                            throw new SQLException("No se obtuvo id_operacion al insertar");
                        }
                        o.setId(rs.getInt("id_operacion"));
                    }
                }

                if (paquetes != null && !paquetes.isEmpty()) {
                    try (PreparedStatement psPaq = conn.prepareStatement(sqlPaquete)) {
                        for (Paquete p : paquetes) {
                            p.setIdOperacion(o.getId());
                            psPaq.setInt(1, o.getId());
                            psPaq.setString(2, p.getNombreProducto());
                            psPaq.setString(3, p.getDescripcion());
                            psPaq.setInt(4, p.getCantidad());
                            try (ResultSet rsPaq = psPaq.executeQuery()) {
                                if (rsPaq.next()) {
                                    p.setId(rsPaq.getInt("id_paquete"));
                                }
                            }
                        }
                    }
                }

                conn.commit();
                return true;
            } catch (Exception ex) {
                conn.rollback();
                throw new RuntimeException("Error en transacción operación + paquetes: " + ex.getMessage(), ex);
            } finally {
                conn.setAutoCommit(autoCommitOriginal);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error de conexión al insertar operación con paquetes: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean actualizar(Operacion o) {
        String sql = "UPDATE " + SCHEMA + "operacion SET "
                   + "id_transportadora = ?, id_usuario = ?, tipo = ?, guia = ?, fecha = ?, hora = ?, "
                   + "estado = ?, remitente = ?, destinatario = ?, telefono_destinatario = ?, "
                   + "peso = ?, costo = ?, observaciones = ?, fecha_hora_entrega = ?, "
                   + "nombre_receptor = ?, documento_receptor = ?, id_usuario_entrega = ? "
                   + "WHERE id_operacion = ?";
        try (Connection conn = ConexionPostgresDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            asignarParametros(ps, o);
            ps.setInt(18, o.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new RuntimeException("Error al actualizar operación: " + e.getMessage(), e);
        }
    }

    public boolean registrarEntrega(int idOperacion, String nombreReceptor, String documentoReceptor, int idUsuarioEntrega) {
        if (nombreReceptor == null || nombreReceptor.isBlank()) {
            throw new IllegalArgumentException("El nombre de quien recibe es obligatorio");
        }
        if (documentoReceptor == null || documentoReceptor.isBlank()) {
            throw new IllegalArgumentException("El documento de quien recibe es obligatorio");
        }
        String sql = "UPDATE " + SCHEMA + "operacion "
                   + "SET estado = 'ENTREGADO', fecha_hora_entrega = now(), "
                   + "nombre_receptor = ?, documento_receptor = ?, id_usuario_entrega = ? "
                   + "WHERE id_operacion = ? AND estado = 'REGISTRADO'";
        try (Connection conn = ConexionPostgresDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, nombreReceptor.trim());
            ps.setString(2, documentoReceptor.trim());
            ps.setInt(3, idUsuarioEntrega);
            ps.setInt(4, idOperacion);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new RuntimeException("Error al registrar entrega: " + e.getMessage(), e);
        }
    }

    public boolean cancelar(int idOperacion) {
        String sql = "UPDATE " + SCHEMA + "operacion "
                   + "SET estado = 'CANCELADO' "
                   + "WHERE id_operacion = ? AND estado = 'REGISTRADO'";
        try (Connection conn = ConexionPostgresDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, idOperacion);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new RuntimeException("Error al cancelar operación: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean eliminar(int id) {
        return cancelar(id);
    }

    @Override
    public Operacion buscarPorId(int id) {
        String sql = "SELECT " + COLUMNAS + " FROM " + SCHEMA + "operacion WHERE id_operacion = ?";
        try (Connection conn = ConexionPostgresDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapearOperacion(rs);
                }
            }
            return null;
        } catch (SQLException e) {
            throw new RuntimeException("Error al buscar operación: " + e.getMessage(), e);
        }
    }

    public List<Operacion> buscarPorGuia(String guia) {
        String sql = "SELECT " + COLUMNAS + " FROM " + SCHEMA + "operacion WHERE guia ILIKE ? ORDER BY fecha DESC, hora DESC, id_operacion DESC";
        return consultarLista(sql, "%" + (guia != null ? guia.trim() : "") + "%");
    }

    public List<Operacion> listarPorFecha(LocalDate fecha) {
        String sql = "SELECT " + COLUMNAS + " FROM " + SCHEMA + "operacion WHERE fecha = ? ORDER BY hora ASC, id_operacion ASC";
        return consultarLista(sql, fecha);
    }

    public List<Operacion> listarPorRangoFechas(LocalDate fechaDesde, LocalDate fechaHasta) {
        return buscarPorFiltro(null, fechaDesde, fechaHasta, null, null);
    }

    public List<Operacion> buscarPorFiltro(String guiaParcial, LocalDate fechaDesde, LocalDate fechaHasta, String tipo, String estado) {
        StringBuilder sql = new StringBuilder("SELECT " + COLUMNAS + " FROM " + SCHEMA + "operacion WHERE 1=1");
        List<Object> params = new ArrayList<>();

        if (guiaParcial != null && !guiaParcial.isBlank()) {
            sql.append(" AND (guia ILIKE ? OR remitente ILIKE ? OR destinatario ILIKE ?)");
            String patron = "%" + guiaParcial.trim() + "%";
            params.add(patron);
            params.add(patron);
            params.add(patron);
        }
        if (fechaDesde != null) {
            sql.append(" AND fecha >= ?");
            params.add(fechaDesde);
        }
        if (fechaHasta != null) {
            sql.append(" AND fecha <= ?");
            params.add(fechaHasta);
        }
        if (tipo != null && !tipo.isBlank() && !"TODOS".equalsIgnoreCase(tipo)) {
            sql.append(" AND tipo = ?");
            params.add(tipo);
        }
        if (estado != null && !estado.isBlank() && !"TODOS".equalsIgnoreCase(estado)) {
            sql.append(" AND estado = ?");
            params.add(estado);
        }

        sql.append(" ORDER BY fecha DESC, hora DESC, id_operacion DESC");

        List<Operacion> lista = new ArrayList<>();
        try (Connection conn = ConexionPostgresDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(mapearOperacion(rs));
                }
            }
            return lista;
        } catch (SQLException e) {
            throw new RuntimeException("Error al filtrar operaciones: " + e.getMessage(), e);
        }
    }

    @Override
    public List<Operacion> listarTodos() {
        String sql = "SELECT " + COLUMNAS + " FROM " + SCHEMA + "operacion ORDER BY fecha DESC, hora DESC, id_operacion DESC";
        return consultarLista(sql, null);
    }

    public ResumenDashboard obtenerResumenDashboard() {
        String sql = "SELECT "
                   + "(SELECT COUNT(*) FROM " + SCHEMA + "operacion WHERE estado = 'REGISTRADO') AS activas, "
                   + "(SELECT COUNT(*) FROM " + SCHEMA + "operacion) AS total_ops, "
                   + "(SELECT COUNT(*) FROM " + SCHEMA + "operacion WHERE tipo = 'ENVIO') AS total_envios, "
                   + "(SELECT COUNT(*) FROM " + SCHEMA + "paquete) AS total_paquetes, "
                   + "(SELECT COUNT(*) FROM " + SCHEMA + "transportadora WHERE activo = TRUE) AS trans_activas, "
                   + "(SELECT COALESCE(SUM(costo), 0) FROM " + SCHEMA + "operacion WHERE estado <> 'CANCELADO') AS ingresos";
        try (Connection conn = ConexionPostgresDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            if (rs.next()) {
                return new ResumenDashboard(
                        rs.getInt("activas"),
                        rs.getInt("total_ops"),
                        rs.getInt("total_envios"),
                        rs.getInt("total_paquetes"),
                        rs.getInt("trans_activas"),
                        rs.getBigDecimal("ingresos")
                );
            }
            return new ResumenDashboard(0, 0, 0, 0, 0, BigDecimal.ZERO);
        } catch (SQLException e) {
            throw new RuntimeException("Error al consultar resumen del panel: " + e.getMessage(), e);
        }
    }

    public List<IngresoPorTransportadora> obtenerIngresosPorTransportadora(LocalDate fecha) {
        String sql = "SELECT t.nombre, COUNT(*) AS envios, COALESCE(SUM(o.costo), 0) AS ingresos "
                   + "FROM " + SCHEMA + "operacion o "
                   + "JOIN " + SCHEMA + "transportadora t ON t.id_transportadora = o.id_transportadora "
                   + "WHERE o.tipo = 'ENVIO' AND o.estado <> 'CANCELADO' AND o.fecha = ? "
                   + "GROUP BY t.id_transportadora, t.nombre "
                   + "ORDER BY ingresos DESC";
        List<IngresoPorTransportadora> lista = new ArrayList<>();
        try (Connection conn = ConexionPostgresDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setObject(1, fecha);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(new IngresoPorTransportadora(
                            rs.getString("nombre"),
                            rs.getInt("envios"),
                            rs.getBigDecimal("ingresos")
                    ));
                }
            }
            return lista;
        } catch (SQLException e) {
            throw new RuntimeException("Error al consultar ingresos por transportadora: " + e.getMessage(), e);
        }
    }

    private List<Operacion> consultarLista(String sql, Object parametro) {
        List<Operacion> lista = new ArrayList<>();
        try (Connection conn = ConexionPostgresDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            if (parametro != null) {
                ps.setObject(1, parametro);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(mapearOperacion(rs));
                }
            }
            return lista;
        } catch (SQLException e) {
            throw new RuntimeException("Error al consultar operaciones: " + e.getMessage(), e);
        }
    }

    private void asignarParametros(PreparedStatement ps, Operacion o) throws SQLException {
        ps.setInt(1, o.getIdTransportadora());
        ps.setInt(2, o.getIdUsuario());
        ps.setString(3, o.getTipo());
        ps.setString(4, o.getGuia());
        ps.setObject(5, o.getFecha());
        ps.setObject(6, o.getHora());
        ps.setString(7, o.getEstado());
        ps.setString(8, o.getRemitente());
        ps.setString(9, o.getDestinatario());
        ps.setString(10, o.getTelefonoDestinatario());
        ps.setBigDecimal(11, o.getPeso());
        ps.setBigDecimal(12, o.getCosto());
        ps.setString(13, o.getObservaciones());
        ps.setObject(14, o.getFechaHoraEntrega());
        ps.setString(15, o.getNombreReceptor());
        ps.setString(16, o.getDocumentoReceptor());
        if (o.getIdUsuarioEntrega() != null) {
            ps.setInt(17, o.getIdUsuarioEntrega());
        } else {
            ps.setNull(17, Types.INTEGER);
        }
    }

    private Operacion mapearOperacion(ResultSet rs) throws SQLException {
        Operacion o = new Operacion();
        o.setId(rs.getInt("id_operacion"));
        o.setIdTransportadora(rs.getInt("id_transportadora"));
        o.setIdUsuario(rs.getInt("id_usuario"));
        o.setTipo(rs.getString("tipo"));
        o.setGuia(rs.getString("guia"));
        o.setFecha(rs.getObject("fecha", LocalDate.class));
        o.setHora(rs.getObject("hora", LocalTime.class));
        o.setEstado(rs.getString("estado"));
        o.setRemitente(rs.getString("remitente"));
        o.setDestinatario(rs.getString("destinatario"));
        o.setTelefonoDestinatario(rs.getString("telefono_destinatario"));
        o.setPeso(rs.getBigDecimal("peso"));
        o.setCosto(rs.getBigDecimal("costo"));
        o.setObservaciones(rs.getString("observaciones"));
        o.setFechaHoraEntrega(rs.getObject("fecha_hora_entrega", OffsetDateTime.class));
        o.setNombreReceptor(rs.getString("nombre_receptor"));
        o.setDocumentoReceptor(rs.getString("documento_receptor"));
        o.setIdUsuarioEntrega(rs.getObject("id_usuario_entrega", Integer.class));
        return o;
    }
}
