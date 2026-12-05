package com.uniajc.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicBoolean;

public class ConexionPostgresDatabase {

    private static final String CONFIG_FILE = "config.properties";
    public static final boolean DEBUG_TIEMPOS = Boolean.getBoolean("ares.debug");

    private static volatile HikariDataSource dataSource;
    private static final AtomicBoolean warmUpIniciado = new AtomicBoolean(false);

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(ConexionPostgresDatabase::closePool, "ares-hikari-shutdown"));
    }

    private ConexionPostgresDatabase() {}

    private static Path resolverRutaConfig() {
        Path enTrabajo = Paths.get(CONFIG_FILE);
        if (Files.isRegularFile(enTrabajo)) {
            return enTrabajo;
        }
        try {
            File origen = new File(ConexionPostgresDatabase.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            Path dirBase = origen.isFile() ? origen.getParentFile().toPath() : origen.toPath();
            Path enApp = dirBase.resolve(CONFIG_FILE);
            if (Files.isRegularFile(enApp)) {
                return enApp;
            }
            if (dirBase.getParent() != null) {
                Path enRaiz = dirBase.getParent().resolve(CONFIG_FILE);
                if (Files.isRegularFile(enRaiz)) {
                    return enRaiz;
                }
            }
        } catch (URISyntaxException | SecurityException ignored) {
        }
        return enTrabajo;
    }

    private static HikariDataSource obtenerDataSource() {
        HikariDataSource ds = dataSource;
        if (ds == null || ds.isClosed()) {
            synchronized (ConexionPostgresDatabase.class) {
                ds = dataSource;
                if (ds == null || ds.isClosed()) {
                    long t0 = System.nanoTime();
                    Properties props = new Properties();
                    Path rutaConfig = resolverRutaConfig();
                    try (FileInputStream fis = new FileInputStream(rutaConfig.toFile())) {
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

    public static void warmUpAsync() {
        if (warmUpIniciado.compareAndSet(false, true)) {
            Thread hiloWarmUp = new Thread(ConexionPostgresDatabase::warmUp, "ares-neon-warmup");
            hiloWarmUp.setDaemon(true);
            hiloWarmUp.start();
        }
    }

    public static void warmUp() {
        long t0 = System.nanoTime();
        try (Connection conn = getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement("SELECT 1 FROM ares.usuario LIMIT 1");
                 ResultSet rs = ps.executeQuery()) {
                rs.next();
            } catch (SQLException ignored) {
                try (PreparedStatement ps = conn.prepareStatement("SELECT 1");
                     ResultSet rs = ps.executeQuery()) {
                    rs.next();
                }
            }
            if (DEBUG_TIEMPOS) {
                System.out.printf("[PERF] Warm-up Neon completado en %.2f ms%n",
                        (System.nanoTime() - t0) / 1_000_000.0);
            }
        } catch (Exception e) {
            warmUpIniciado.set(false);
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
        warmUpIniciado.set(false);
    }
}
