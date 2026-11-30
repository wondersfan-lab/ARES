package com.uniajc.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.io.FileInputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Properties;

public class ConexionPostgresDatabase {

    private static final String CONFIG_FILE = "config.properties";
    /** Activar con -Dares.debug=true para ver tiempos de conexión y consultas en consola. */
    public static final boolean DEBUG_TIEMPOS = Boolean.getBoolean("ares.debug");

    private static volatile HikariDataSource dataSource;

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(ConexionPostgresDatabase::closePool, "ares-hikari-shutdown"));
    }

    private ConexionPostgresDatabase() {}

    private static HikariDataSource obtenerDataSource() {
        HikariDataSource ds = dataSource;
        if (ds == null || ds.isClosed()) {
            synchronized (ConexionPostgresDatabase.class) {
                ds = dataSource;
                if (ds == null || ds.isClosed()) {
                    long t0 = System.nanoTime();
                    Properties props = new Properties();
                    try (FileInputStream fis = new FileInputStream(CONFIG_FILE)) {
                        props.load(fis);
                    } catch (IOException e) {
                        throw new RuntimeException("No se encontró o no se pudo leer el archivo " + CONFIG_FILE, e);
                    }

                    String host = props.getProperty("db.host");
                    String port = props.getProperty("db.port", "5432");
                    String dbName = props.getProperty("db.name");
                    String user = props.getProperty("db.user");
                    String password = props.getProperty("db.password");
                    String sslMode = props.getProperty("db.sslmode", "require");

                    String url = String.format("jdbc:postgresql://%s:%s/%s?sslmode=%s", host, port, dbName, sslMode);

                    HikariConfig config = new HikariConfig();
                    config.setPoolName("ARES-HikariPool");
                    config.setJdbcUrl(url);
                    config.setUsername(user);
                    config.setPassword(password);
                    config.setMaximumPoolSize(5);
                    config.setMinimumIdle(2);
                    config.setConnectionTimeout(10000);
                    config.setIdleTimeout(300000);
                    config.setKeepaliveTime(60000);
                    config.setMaxLifetime(600000);

                    dataSource = new HikariDataSource(config);
                    ds = dataSource;
                    if (DEBUG_TIEMPOS) {
                        System.out.printf("[PERF] HikariDataSource inicializado en %.2f ms%n",
                                (System.nanoTime() - t0) / 1_000_000.0);
                    }
                }
            }
        }
        return ds;
    }

    public static Connection getConnection() throws SQLException {
        long t0 = System.nanoTime();
        Connection conn = obtenerDataSource().getConnection();
        if (DEBUG_TIEMPOS) {
            System.out.printf("[PERF] getConnection() del pool tardó %.2f ms%n",
                    (System.nanoTime() - t0) / 1_000_000.0);
        }
        return conn;
    }

    /**
     * Inicializa el pool y ejecuta SELECT 1 en segundo plano para despertar Neon Cloud.
     */
    public static void warmUp() {
        long t0 = System.nanoTime();
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT 1");
             ResultSet rs = ps.executeQuery()) {
            if (rs.next() && DEBUG_TIEMPOS) {
                System.out.printf("[PERF] Warm-up Neon (SELECT 1) completado en %.2f ms%n",
                        (System.nanoTime() - t0) / 1_000_000.0);
            }
        } catch (Exception e) {
            if (DEBUG_TIEMPOS) {
                System.out.println("[PERF] Warm-up silencioso falló (se reintentará en login): " + e.getMessage());
            }
        }
    }

    public static synchronized void closePool() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
            if (DEBUG_TIEMPOS) {
                System.out.println("[PERF] HikariDataSource cerrado correctamente.");
            }
        }
    }
}
