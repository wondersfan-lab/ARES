package com.uniajc.dao;

import com.uniajc.config.ConexionPostgresDatabase;
import com.uniajc.modelo.Tarifa;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class TarifaDAO implements BaseDAO<Tarifa> {

    private static final String SCHEMA = "ares.";
    private static final String COLUMNAS = "id_tarifa, id_transportadora, peso_min, peso_max, valor";

    @Override
    public boolean insertar(Tarifa t) {
        if (!t.esRangoValido()) {
            throw new IllegalArgumentException("Rango de tarifa inválido: peso mínimo >= 0, peso máximo > peso mínimo y valor >= 0");
        }
        if (existeSolapamiento(t.getIdTransportadora(), t.getPesoMin(), t.getPesoMax(), null)) {
            throw new IllegalArgumentException("El rango de peso se solapa con otra tarifa existente de esta transportadora");
        }

        String sql = "INSERT INTO " + SCHEMA + "tarifa (id_transportadora, peso_min, peso_max, valor) "
                   + "VALUES (?, ?, ?, ?) RETURNING id_tarifa";
        try (Connection conn = ConexionPostgresDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, t.getIdTransportadora());
            ps.setBigDecimal(2, t.getPesoMin());
            ps.setBigDecimal(3, t.getPesoMax());
            ps.setBigDecimal(4, t.getValor());

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    t.setId(rs.getInt("id_tarifa"));
                    return true;
                }
            }
            return false;
        } catch (SQLException e) {
            throw new RuntimeException("Error al insertar tarifa: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean actualizar(Tarifa t) {
        if (!t.esRangoValido()) {
            throw new IllegalArgumentException("Rango de tarifa inválido: peso mínimo >= 0, peso máximo > peso mínimo y valor >= 0");
        }
        if (existeSolapamiento(t.getIdTransportadora(), t.getPesoMin(), t.getPesoMax(), t.getId())) {
            throw new IllegalArgumentException("El rango de peso se solapa con otra tarifa existente de esta transportadora");
        }

        String sql = "UPDATE " + SCHEMA + "tarifa SET id_transportadora = ?, peso_min = ?, peso_max = ?, valor = ? "
                   + "WHERE id_tarifa = ?";
        try (Connection conn = ConexionPostgresDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, t.getIdTransportadora());
            ps.setBigDecimal(2, t.getPesoMin());
            ps.setBigDecimal(3, t.getPesoMax());
            ps.setBigDecimal(4, t.getValor());
            ps.setInt(5, t.getId());

            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new RuntimeException("Error al actualizar tarifa: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean eliminar(int id) {
        String sql = "DELETE FROM " + SCHEMA + "tarifa WHERE id_tarifa = ?";
        try (Connection conn = ConexionPostgresDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new RuntimeException("Error al eliminar tarifa: " + e.getMessage(), e);
        }
    }

    @Override
    public Tarifa buscarPorId(int id) {
        String sql = "SELECT " + COLUMNAS + " FROM " + SCHEMA + "tarifa WHERE id_tarifa = ?";
        try (Connection conn = ConexionPostgresDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapearTarifa(rs);
                }
            }
            return null;
        } catch (SQLException e) {
            throw new RuntimeException("Error al buscar tarifa: " + e.getMessage(), e);
        }
    }

    @Override
    public List<Tarifa> listarTodos() {
        String sql = "SELECT " + COLUMNAS + " FROM " + SCHEMA + "tarifa ORDER BY id_transportadora ASC, peso_min ASC";
        List<Tarifa> lista = new ArrayList<>();
        try (Connection conn = ConexionPostgresDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                lista.add(mapearTarifa(rs));
            }
            return lista;
        } catch (SQLException e) {
            throw new RuntimeException("Error al listar tarifas: " + e.getMessage(), e);
        }
    }

    public List<Tarifa> listarPorTransportadora(int idTransportadora) {
        String sql = "SELECT " + COLUMNAS + " FROM " + SCHEMA + "tarifa WHERE id_transportadora = ? ORDER BY peso_min ASC";
        List<Tarifa> lista = new ArrayList<>();
        try (Connection conn = ConexionPostgresDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, idTransportadora);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(mapearTarifa(rs));
                }
            }
            return lista;
        } catch (SQLException e) {
            throw new RuntimeException("Error al listar tarifas de la transportadora: " + e.getMessage(), e);
        }
    }

    public Tarifa buscarTarifaParaPeso(int idTransportadora, BigDecimal peso) {
        String sql = "SELECT " + COLUMNAS + " FROM " + SCHEMA + "tarifa "
                   + "WHERE id_transportadora = ? AND ? > peso_min AND ? <= peso_max "
                   + "ORDER BY peso_min ASC LIMIT 1";
        try (Connection conn = ConexionPostgresDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, idTransportadora);
            ps.setBigDecimal(2, peso);
            ps.setBigDecimal(3, peso);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapearTarifa(rs);
                }
            }
            return null;
        } catch (SQLException e) {
            throw new RuntimeException("Error al buscar tarifa por peso: " + e.getMessage(), e);
        }
    }

    public boolean existeSolapamiento(int idTransportadora, BigDecimal pesoMin, BigDecimal pesoMax, Integer idExcluir) {
        String sql = "SELECT 1 FROM " + SCHEMA + "tarifa "
                   + "WHERE id_transportadora = ? "
                   + "AND id_tarifa <> COALESCE(?, -1) "
                   + "AND ? < peso_max AND ? > peso_min "
                   + "LIMIT 1";
        try (Connection conn = ConexionPostgresDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, idTransportadora);
            if (idExcluir != null) {
                ps.setInt(2, idExcluir);
            } else {
                ps.setNull(2, Types.INTEGER);
            }
            ps.setBigDecimal(3, pesoMin);
            ps.setBigDecimal(4, pesoMax);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error al validar solapamiento de tarifas: " + e.getMessage(), e);
        }
    }

    private Tarifa mapearTarifa(ResultSet rs) throws SQLException {
        Tarifa t = new Tarifa();
        t.setId(rs.getInt("id_tarifa"));
        t.setIdTransportadora(rs.getInt("id_transportadora"));
        t.setPesoMin(rs.getBigDecimal("peso_min"));
        t.setPesoMax(rs.getBigDecimal("peso_max"));
        t.setValor(rs.getBigDecimal("valor"));
        return t;
    }
}
