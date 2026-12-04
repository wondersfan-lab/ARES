package com.uniajc.controlador;

import com.uniajc.config.ConexionPostgresDatabase;
import com.uniajc.dao.OperacionDAO;
import com.uniajc.dao.OperacionDAO.ResumenDashboard;
import com.uniajc.dao.PaqueteDAO;
import com.uniajc.dao.TarifaDAO;
import com.uniajc.dao.TransportadoraDAO;
import com.uniajc.dao.UsuarioDAO;
import com.uniajc.modelo.Operacion;
import com.uniajc.modelo.Paquete;
import com.uniajc.modelo.Tarifa;
import com.uniajc.modelo.Transportadora;
import com.uniajc.modelo.Usuario;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public class PrincipalController {

    private final AtomicInteger tareasActivas = new AtomicInteger(0);

    @FXML private HBox barraTitulo;
    @FXML private Label lblEstadoCarga;
    @FXML private Label lblInicialesUsuario;
    @FXML private Label lblNombreUsuario;
    @FXML private Label lblRolUsuario;
    @FXML private VBox boxAvatar;
    @FXML private Label lblEtiquetaConfiguracion;
    @FXML private Label lblBadgeEnvios;

    @FXML private StackPane stackPantallas;
    @FXML private VBox vistaDashboard;
    @FXML private VBox vistaEnvios;
    @FXML private VBox vistaPaquetes;
    @FXML private VBox vistaRecepcion;
    @FXML private VBox vistaTarifas;
    @FXML private VBox vistaUsuarios;

    @FXML private DashboardController vistaDashboardController;
    @FXML private EnviosController vistaEnviosController;
    @FXML private PaquetesController vistaPaquetesController;
    @FXML private RecepcionController vistaRecepcionController;
    @FXML private TransportadorasTarifasController vistaTarifasController;
    @FXML private UsuariosController vistaUsuariosController;

    @FXML private Button btnNavPrincipal;
    @FXML private Button btnNavEnvios;
    @FXML private Button btnNavPaquetes;
    @FXML private Button btnNavRecepcion;
    @FXML private Button btnNavTarifas;
    @FXML private Button btnNavUsuarios;

    private final OperacionDAO operacionDAO = new OperacionDAO();
    private final PaqueteDAO paqueteDAO = new PaqueteDAO();
    private final TransportadoraDAO transportadoraDAO = new TransportadoraDAO();
    private final TarifaDAO tarifaDAO = new TarifaDAO();
    private final UsuarioDAO usuarioDAO = new UsuarioDAO();

    private final Map<Integer, Transportadora> mapaTransportadoras = new ConcurrentHashMap<>();
    private final Map<Integer, Operacion> mapaOperaciones = new ConcurrentHashMap<>();
    private volatile List<Transportadora> transportadorasCache = Collections.emptyList();
    private volatile List<Operacion> operacionesCache = Collections.emptyList();

    private double xOffset = 0;
    private double yOffset = 0;

    @FXML
    public void initialize() {
        configurarArrastreVentana();
        configurarPermisosRol();

        vistaDashboardController.configurar(this);
        vistaEnviosController.configurar(this);
        vistaPaquetesController.configurar(this);
        vistaRecepcionController.configurar(this);
        vistaTarifasController.configurar(this);
        vistaUsuariosController.configurar(this);

        cambiarVista(vistaDashboard, btnNavPrincipal);
        cargarDatosDesdeDAO();
    }

    public static void cerrarExecutor() {
        UIHelper.cerrarExecutor();
    }

    public void iniciarIndicadorCarga() {
        if (tareasActivas.incrementAndGet() > 0 && lblEstadoCarga != null) {
            Platform.runLater(() -> lblEstadoCarga.setText("Cargando..."));
        }
    }

    public void finalizarIndicadorCarga(String textoOpcional) {
        int restantes = tareasActivas.decrementAndGet();
        if (restantes <= 0) {
            tareasActivas.set(0);
            if (lblEstadoCarga != null) {
                String msg = (textoOpcional != null && !textoOpcional.isBlank())
                        ? textoOpcional : "Conectado a Neon";
                Platform.runLater(() -> lblEstadoCarga.setText(msg));
            }
        }
    }

    public void actualizarMensajeBarra(String mensaje) {
        if (lblEstadoCarga != null && mensaje != null) {
            Platform.runLater(() -> lblEstadoCarga.setText(mensaje));
        }
    }

    public void ejecutarEscrituraAsync(Runnable accionBD, Runnable alTerminarEnUI, String tituloError) {
        ejecutarEscrituraAsync(accionBD, alTerminarEnUI, null, tituloError);
    }

    public void ejecutarEscrituraAsync(Runnable accionBD, Runnable alTerminarEnUI, Runnable alFinalizarSiempre, String tituloError) {
        iniciarIndicadorCarga();
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() {
                accionBD.run();
                return null;
            }
        };
        task.setOnSucceeded(e -> {
            finalizarIndicadorCarga(null);
            if (alFinalizarSiempre != null) {
                alFinalizarSiempre.run();
            }
            if (alTerminarEnUI != null) {
                alTerminarEnUI.run();
            }
        });
        task.setOnFailed(e -> {
            finalizarIndicadorCarga(null);
            if (alFinalizarSiempre != null) {
                alFinalizarSiempre.run();
            }
            Throwable ex = task.getException();
            UIHelper.mostrarError(tituloError, ex != null ? ex.getMessage() : "Error en la operación");
        });
        UIHelper.executor().submit(task);
    }

    public void cargarDatosDesdeDAO() {
        cargarTransportadorasAsync();
        cargarOperacionesAsync();
        cargarPaquetesAsync();
        cargarTarifasAsync();
        if (UIHelper.esAdministradorActual()) {
            cargarUsuariosAsync();
        }
    }

    public void cargarResumenDashboardAsync() {
        iniciarIndicadorCarga();
        Task<ResumenDashboard> task = new Task<>() {
            @Override
            protected ResumenDashboard call() {
                return operacionDAO.obtenerResumenDashboard();
            }
        };
        task.setOnSucceeded(e -> {
            ResumenDashboard res = task.getValue();
            vistaDashboardController.actualizarResumenKPI(res);
            lblBadgeEnvios.setText(String.valueOf(res.totalEnvios()));
            finalizarIndicadorCarga(null);
        });
        task.setOnFailed(e -> finalizarIndicadorCarga(null));
        UIHelper.executor().submit(task);
    }

    public void cargarTransportadorasAsync() {
        iniciarIndicadorCarga();
        Task<List<Transportadora>> task = new Task<>() {
            @Override
            protected List<Transportadora> call() {
                return transportadoraDAO.listarTodos();
            }
        };
        task.setOnSucceeded(e -> {
            List<Transportadora> lista = task.getValue();
            transportadorasCache = lista;
            mapaTransportadoras.clear();
            for (Transportadora t : lista) {
                mapaTransportadoras.put(t.getId(), t);
            }
            vistaEnviosController.actualizarTransportadoras(lista);
            vistaRecepcionController.actualizarTransportadoras(lista);
            vistaPaquetesController.actualizarTransportadoras(lista);
            vistaTarifasController.actualizarTransportadoras(lista);
            vistaDashboardController.refrescarTabla();
            cargarResumenDashboardAsync();
            finalizarIndicadorCarga(null);
        });
        task.setOnFailed(e -> finalizarIndicadorCarga(null));
        UIHelper.executor().submit(task);
    }

    public void refrescarOperacionesYPaquetesAsync() {
        cargarOperacionesAsync();
        cargarPaquetesAsync();
    }

    public void cargarOperacionesAsync() {
        iniciarIndicadorCarga();
        Task<List<Operacion>> task = new Task<>() {
            @Override
            protected List<Operacion> call() {
                return operacionDAO.listarTodos();
            }
        };
        task.setOnSucceeded(e -> {
            List<Operacion> lista = task.getValue();
            operacionesCache = lista;
            mapaOperaciones.clear();
            for (Operacion op : lista) {
                mapaOperaciones.put(op.getId(), op);
            }
            vistaDashboardController.actualizarOperaciones(lista);
            vistaEnviosController.actualizarOperaciones(lista);
            vistaRecepcionController.actualizarOperaciones(lista);
            vistaPaquetesController.actualizarOperaciones(lista);
            cargarResumenDashboardAsync();
            finalizarIndicadorCarga(null);
        });
        task.setOnFailed(e -> finalizarIndicadorCarga(null));
        UIHelper.executor().submit(task);
    }

    public void cargarPaquetesAsync() {
        iniciarIndicadorCarga();
        Task<List<Paquete>> task = new Task<>() {
            @Override
            protected List<Paquete> call() {
                return paqueteDAO.listarTodos();
            }
        };
        task.setOnSucceeded(e -> {
            vistaPaquetesController.actualizarPaquetes(task.getValue());
            cargarResumenDashboardAsync();
            finalizarIndicadorCarga(null);
        });
        task.setOnFailed(e -> finalizarIndicadorCarga(null));
        UIHelper.executor().submit(task);
    }

    public void cargarTarifasAsync() {
        iniciarIndicadorCarga();
        Task<List<Tarifa>> task = new Task<>() {
            @Override
            protected List<Tarifa> call() {
                return tarifaDAO.listarTodos();
            }
        };
        task.setOnSucceeded(e -> {
            List<Tarifa> lista = task.getValue();
            vistaTarifasController.actualizarTarifas(lista);
            vistaEnviosController.actualizarTarifas(lista);
            finalizarIndicadorCarga(null);
        });
        task.setOnFailed(e -> finalizarIndicadorCarga(null));
        UIHelper.executor().submit(task);
    }

    public void cargarUsuariosAsync() {
        if (!UIHelper.esAdministradorActual()) {
            return;
        }
        iniciarIndicadorCarga();
        Task<List<Usuario>> task = new Task<>() {
            @Override
            protected List<Usuario> call() {
                return usuarioDAO.listarTodos();
            }
        };
        task.setOnSucceeded(e -> {
            vistaUsuariosController.actualizarUsuarios(task.getValue());
            finalizarIndicadorCarga(null);
        });
        task.setOnFailed(e -> finalizarIndicadorCarga(null));
        UIHelper.executor().submit(task);
    }

    public String obtenerNombreTransportadora(int idTransportadora) {
        Transportadora t = mapaTransportadoras.get(idTransportadora);
        return t != null ? t.getNombre() : ("#" + idTransportadora);
    }

    public Transportadora buscarTransportadoraPorNombre(String nombre) {
        if (nombre == null) {
            return null;
        }
        for (Transportadora t : transportadorasCache) {
            if (nombre.equals(t.getNombre())) {
                return t;
            }
        }
        return null;
    }

    public String obtenerGuiaPorIdOperacion(int idOperacion) {
        Operacion op = mapaOperaciones.get(idOperacion);
        return op != null ? op.toString() : ("Operación #" + idOperacion);
    }

    public List<Operacion> getOperacionesCache() {
        return operacionesCache;
    }

    public List<Transportadora> getTransportadorasCache() {
        return transportadorasCache;
    }

    private void configurarPermisosRol() {
        Usuario user = SesionActual.getInstancia().getUsuarioLogueado();
        if (user != null) {
            lblNombreUsuario.setText(user.getNombre());
            lblRolUsuario.setText(user.getRol());

            if (user.esAdministrador()) {
                lblInicialesUsuario.setText("AD");
                boxAvatar.setStyle("-fx-background-color: #1DB954; -fx-background-radius: 500; -fx-min-width: 35; -fx-min-height: 35;");
                lblRolUsuario.setStyle("-fx-text-fill: #1ED760; -fx-background-color: #0F2E1B; -fx-padding: 2 6; -fx-background-radius: 4; -fx-font-size: 10px;");
            } else {
                lblInicialesUsuario.setText("OP");
                boxAvatar.setStyle("-fx-background-color: #F59B23; -fx-background-radius: 500; -fx-min-width: 35; -fx-min-height: 35;");
                lblRolUsuario.setStyle("-fx-text-fill: #F59B23; -fx-background-color: #33240A; -fx-padding: 2 6; -fx-background-radius: 4; -fx-font-size: 10px;");

                UIHelper.mostrarVisible(lblEtiquetaConfiguracion, false);
                UIHelper.mostrarVisible(btnNavTarifas, false);
                UIHelper.mostrarVisible(btnNavUsuarios, false);
            }
        }
    }

    private void configurarArrastreVentana() {
        if (barraTitulo != null) {
            barraTitulo.setOnMousePressed(event -> {
                xOffset = event.getSceneX();
                yOffset = event.getSceneY();
            });
            barraTitulo.setOnMouseDragged(event -> {
                Stage stage = (Stage) barraTitulo.getScene().getWindow();
                if (!stage.isMaximized()) {
                    stage.setX(event.getScreenX() - xOffset);
                    stage.setY(event.getScreenY() - yOffset);
                }
            });
        }
    }

    private void cambiarVista(VBox vistaActiva, Button botonActivo) {
        VBox[] vistas = {vistaDashboard, vistaEnvios, vistaPaquetes, vistaRecepcion, vistaTarifas, vistaUsuarios};
        for (VBox v : vistas) {
            UIHelper.mostrarVisible(v, v == vistaActiva);
        }

        Button[] botones = {btnNavPrincipal, btnNavEnvios, btnNavPaquetes, btnNavRecepcion, btnNavTarifas, btnNavUsuarios};
        for (Button b : botones) {
            b.getStyleClass().remove("nav-btn-active");
        }
        botonActivo.getStyleClass().add("nav-btn-active");
    }

    @FXML public void mostrarVistaPrincipal() { cambiarVista(vistaDashboard, btnNavPrincipal); }
    @FXML public void mostrarVistaEnvios() { cambiarVista(vistaEnvios, btnNavEnvios); }
    @FXML public void mostrarVistaPaquetes() { cambiarVista(vistaPaquetes, btnNavPaquetes); }
    @FXML public void mostrarVistaRecepcion() { cambiarVista(vistaRecepcion, btnNavRecepcion); }

    @FXML
    public void mostrarVistaTarifas() {
        if (UIHelper.esAdministradorActual()) {
            cambiarVista(vistaTarifas, btnNavTarifas);
        }
    }

    @FXML
    public void mostrarVistaUsuarios() {
        if (UIHelper.esAdministradorActual()) {
            cambiarVista(vistaUsuarios, btnNavUsuarios);
        }
    }

    @FXML
    private void minimizarVentana() {
        Stage stage = (Stage) barraTitulo.getScene().getWindow();
        stage.setIconified(true);
    }

    @FXML
    private void alternarMaximizarVentana() {
        Stage stage = (Stage) barraTitulo.getScene().getWindow();
        stage.setMaximized(!stage.isMaximized());
    }

    @FXML
    private void cerrarAplicacion() {
        if (UIHelper.confirmar("Confirmar salida", "¿Desea cerrar la aplicación ARES?")) {
            cerrarExecutor();
            ConexionPostgresDatabase.closePool();
            Platform.exit();
            System.exit(0);
        }
    }

    @FXML
    private void cerrarSesion() {
        if (UIHelper.confirmar("Cerrar Sesión", "¿Desea cerrar sesión y volver al inicio?")) {
            SesionActual.getInstancia().cerrarSesion();
            try {
                Parent root = FXMLLoader.load(getClass().getResource("/vistas/login.fxml"));
                Stage stage = (Stage) barraTitulo.getScene().getWindow();
                stage.getScene().setRoot(root);
            } catch (IOException e) {
                UIHelper.mostrarError("Error", "No se pudo cargar la pantalla de inicio de sesión.");
            }
        }
    }
}
