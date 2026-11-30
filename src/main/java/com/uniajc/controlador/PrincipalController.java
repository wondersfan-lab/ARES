package com.uniajc.controlador;

import com.uniajc.config.ConexionPostgresDatabase;
import com.uniajc.dao.OperacionDAO;
import com.uniajc.dao.PaqueteDAO;
import com.uniajc.dao.TarifaDAO;
import com.uniajc.dao.TransportadoraDAO;
import com.uniajc.dao.UsuarioDAO;
import com.uniajc.modelo.Operacion;
import com.uniajc.modelo.Paquete;
import com.uniajc.modelo.Tarifa;
import com.uniajc.modelo.Transportadora;
import com.uniajc.modelo.Usuario;
import com.uniajc.servicios.CalculadoraTarifaService;
import com.uniajc.servicios.CalculadoraTarifaService.ResultadoCalculoTarifa;
import com.uniajc.servicios.ExportadorExcel;
import com.uniajc.servicios.ExportadorExcel.ResultadoExportacion;
import com.uniajc.servicios.ParserPeso;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.io.IOException;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public class PrincipalController {

    // Executor de hilos daemon para ejecutar consultas en paralelo sin bloquear el hilo de JavaFX
    private static final ExecutorService DB_EXECUTOR = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "ares-bg-worker");
        t.setDaemon(true);
        return t;
    });

    // Control de concurrencia para que dos exportaciones a Excel no se solapen
    private final AtomicBoolean sincronizandoExcel = new AtomicBoolean(false);
    private final AtomicBoolean pendienteReintentoExcel = new AtomicBoolean(false);
    private final AtomicInteger tareasActivas = new AtomicInteger(0);

    // --- VARIABLES DE VENTANA (Arrastre) ---
    @FXML private HBox barraTitulo;
    @FXML private Label lblEstadoCarga;
    private double xOffset = 0;
    private double yOffset = 0;

    // --- PERFIL DE USUARIO ---
    @FXML private Label lblInicialesUsuario;
    @FXML private Label lblNombreUsuario;
    @FXML private Label lblRolUsuario;
    @FXML private VBox boxAvatar;
    @FXML private Label lblEtiquetaConfiguracion;
    @FXML private Label lblBadgeEnvios;

    // --- NAVEGACIÓN ---
    @FXML private StackPane stackPantallas;
    @FXML private VBox vistaPrincipal;
    @FXML private VBox vistaEnvios;
    @FXML private VBox vistaPaquetes;
    @FXML private VBox vistaRecepcion;
    @FXML private VBox vistaTarifas;
    @FXML private VBox vistaUsuarios;

    @FXML private Button btnNavPrincipal;
    @FXML private Button btnNavEnvios;
    @FXML private Button btnNavPaquetes;
    @FXML private Button btnNavRecepcion;
    @FXML private Button btnNavTarifas;
    @FXML private Button btnNavUsuarios;

    // Botones de actualización de Excel
    @FXML private Button btnExcelPrincipal;
    @FXML private Button btnExcelEnvios;
    @FXML private Button btnExcelRecepcion;

    // --- 1. PANEL PRINCIPAL ---
    @FXML private Label lblTotalEnviosHoy;
    @FXML private Label lblTotalPaquetes;
    @FXML private Label lblTotalTransportadoras;
    @FXML private Label lblIngresosTotales;
    @FXML private TableView<Operacion> tblOperaciones;
    @FXML private TableColumn<Operacion, Integer> colId;
    @FXML private TableColumn<Operacion, String> colCodigoSeguimiento;
    @FXML private TableColumn<Operacion, String> colTipoOperacion;
    @FXML private TableColumn<Operacion, String> colRemitente;
    @FXML private TableColumn<Operacion, String> colDestinatario;
    @FXML private TableColumn<Operacion, String> colEstado;
    @FXML private TableColumn<Operacion, BigDecimal> colCostoTotal;

    // --- 2. GESTIÓN DE ENVÍOS ---
    @FXML private ComboBox<String> cmbEnvioTransportadora;
    @FXML private TextField txtEnvioGuia;
    @FXML private TextField txtEnvioRemitente;
    @FXML private TextField txtEnvioDestinatario;
    @FXML private TextField txtEnvioPeso;
    @FXML private TextField txtEnvioCosto;
    @FXML private TextField txtEnvioObservaciones;
    @FXML private TextField txtEnvioLargo;
    @FXML private TextField txtEnvioAncho;
    @FXML private TextField txtEnvioAlto;
    @FXML private Label lblErrorPesoEnvio;
    @FXML private Label lblResumenTarifaEnvio;
    @FXML private Button btnCalcularTarifaEnvio;
    @FXML private Button btnGuardarEnvio;
    @FXML private TableView<Operacion> tblEnvios;
    @FXML private TableColumn<Operacion, Integer> colEnvId;
    @FXML private TableColumn<Operacion, String> colEnvGuia;
    @FXML private TableColumn<Operacion, String> colEnvRemitente;
    @FXML private TableColumn<Operacion, String> colEnvDestinatario;
    @FXML private TableColumn<Operacion, BigDecimal> colEnvPeso;
    @FXML private TableColumn<Operacion, BigDecimal> colEnvCosto;
    @FXML private TableColumn<Operacion, String> colEnvEstado;

    // --- 3. PAQUETES Y GUÍAS ---
    @FXML private ComboBox<String> cmbPaqueteOperacion;
    @FXML private TextField txtPaqueteProducto;
    @FXML private TextField txtPaqueteCantidad;
    @FXML private TextField txtPaqueteDescripcion;
    @FXML private TableView<Paquete> tblPaquetes;
    @FXML private TableColumn<Paquete, Integer> colPaqId;
    @FXML private TableColumn<Paquete, Integer> colPaqIdOperacion;
    @FXML private TableColumn<Paquete, String> colPaqProducto;
    @FXML private TableColumn<Paquete, String> colPaqDescripcion;
    @FXML private TableColumn<Paquete, Integer> colPaqCantidad;

    // --- 4. RECEPCIÓN Y ENTREGA ---
    @FXML private ComboBox<String> cmbRecepcionTransportadora;
    @FXML private TextField txtRecepcionGuia;
    @FXML private TextField txtRecepcionRemitente;
    @FXML private TextField txtRecepcionDestinatario;
    @FXML private TextField txtRecepcionObservaciones;
    @FXML private TableView<Operacion> tblRecepciones;
    @FXML private TableColumn<Operacion, Integer> colRecId;
    @FXML private TableColumn<Operacion, String> colRecGuia;
    @FXML private TableColumn<Operacion, String> colRecRemitente;
    @FXML private TableColumn<Operacion, String> colRecDestinatario;
    @FXML private TableColumn<Operacion, String> colRecObservaciones;
    @FXML private TableColumn<Operacion, String> colRecEstado;

    // --- 5. TRANSPORTADORAS Y TARIFAS ---
    @FXML private TextField txtTransNombre;
    @FXML private TextField txtTransNit;
    @FXML private TextField txtTransTelefono;
    @FXML private TextField txtTransDireccion;
    @FXML private ComboBox<String> cmbTransServicio;
    @FXML private TableView<Transportadora> tblTransportadoras;
    @FXML private TableColumn<Transportadora, Integer> colTransId;
    @FXML private TableColumn<Transportadora, String> colTransNombre;
    @FXML private TableColumn<Transportadora, String> colTransNit;
    @FXML private TableColumn<Transportadora, String> colTransTelefono;
    @FXML private TableColumn<Transportadora, String> colTransDireccion;
    @FXML private TableColumn<Transportadora, String> colTransServicio;

    @FXML private ComboBox<String> cmbTarifaTransportadora;
    @FXML private TextField txtTarifaPesoMin;
    @FXML private TextField txtTarifaPesoMax;
    @FXML private TextField txtTarifaValor;
    @FXML private TableView<Tarifa> tblTarifas;
    @FXML private TableColumn<Tarifa, Integer> colTarId;
    @FXML private TableColumn<Tarifa, Integer> colTarIdTransportadora;
    @FXML private TableColumn<Tarifa, BigDecimal> colTarPesoMin;
    @FXML private TableColumn<Tarifa, BigDecimal> colTarPesoMax;
    @FXML private TableColumn<Tarifa, BigDecimal> colTarValor;

    // --- 6. GESTIÓN DE USUARIOS ---
    @FXML private TextField txtUsuNombre;
    @FXML private TextField txtUsuLogin;
    @FXML private PasswordField txtUsuContrasena;
    @FXML private TextField txtUsuTelefono;
    @FXML private TextField txtUsuEmail;
    @FXML private ComboBox<String> cmbUsuRol;
    @FXML private TableView<Usuario> tblUsuarios;
    @FXML private TableColumn<Usuario, Integer> colUsuId;
    @FXML private TableColumn<Usuario, String> colUsuNombre;
    @FXML private TableColumn<Usuario, String> colUsuLogin;
    @FXML private TableColumn<Usuario, String> colUsuTelefono;
    @FXML private TableColumn<Usuario, String> colUsuEmail;
    @FXML private TableColumn<Usuario, String> colUsuRol;
    @FXML private TableColumn<Usuario, Boolean> colUsuActivo;

    // --- OBJETOS DAO Y SERVICIOS ---
    private final OperacionDAO operacionDAO = new OperacionDAO();
    private final PaqueteDAO paqueteDAO = new PaqueteDAO();
    private final TransportadoraDAO transportadoraDAO = new TransportadoraDAO();
    private final TarifaDAO tarifaDAO = new TarifaDAO();
    private final UsuarioDAO usuarioDAO = new UsuarioDAO();
    private final CalculadoraTarifaService calculadoraTarifaService = new CalculadoraTarifaService();

    // Caché en memoria de tarifas por transportadora para no consultar la BD en cada pulsación
    private final Map<Integer, List<Tarifa>> cacheTarifasPorTransportadora = new ConcurrentHashMap<>();
    private PauseTransition debounceCalculoEnvio;
    private ResultadoCalculoTarifa ultimoCalculoValido = null;
    private boolean ignorarEventosPeso = false;

    // --- LISTAS OBSERVABLES ---
    private final ObservableList<Operacion> listaOperaciones = FXCollections.observableArrayList();
    private final ObservableList<Operacion> listaEnvios = FXCollections.observableArrayList();
    private final ObservableList<Operacion> listaRecepciones = FXCollections.observableArrayList();
    private final ObservableList<Paquete> listaPaquetes = FXCollections.observableArrayList();
    private final ObservableList<Transportadora> listaTransportadoras = FXCollections.observableArrayList();
    private final ObservableList<Tarifa> listaTarifas = FXCollections.observableArrayList();
    private final ObservableList<Usuario> listaUsuarios = FXCollections.observableArrayList();

    // Objetos seleccionados para edición simple
    private Operacion envioEditando = null;
    private Operacion recepcionEditando = null;
    private Paquete paqueteEditando = null;
    private Transportadora transportadoraEditando = null;
    private Tarifa tarifaEditando = null;
    private Usuario usuarioEditando = null;

    @FXML
    public void initialize() {
        configurarArrastreVentana();
        configurarPermisosRol();
        configurarCombosFijos();
        configurarFormularioEnvio();
        configurarColumnasTablas();
        cargarDatosDesdeDAO();
    }

    public static void cerrarExecutor() {
        DB_EXECUTOR.shutdownNow();
    }

    private void iniciarIndicadorCarga() {
        if (tareasActivas.incrementAndGet() > 0 && lblEstadoCarga != null) {
            Platform.runLater(() -> lblEstadoCarga.setText("⏳ Cargando..."));
        }
    }

    private void finalizarIndicadorCarga(String textoOpcional) {
        int restantes = tareasActivas.decrementAndGet();
        if (restantes <= 0) {
            tareasActivas.set(0);
            if (lblEstadoCarga != null) {
                String msg = (textoOpcional != null && !textoOpcional.isBlank())
                        ? textoOpcional : "● Conectado a Neon";
                Platform.runLater(() -> lblEstadoCarga.setText(msg));
            }
        }
    }

    private void configurarPermisosRol() {
        Usuario user = SesionActual.getInstancia().getUsuarioLogueado();
        if (user != null) {
            lblNombreUsuario.setText(user.getNombre());
            String rolText = user.getRol();
            lblRolUsuario.setText(rolText);

            if (Usuario.ADMINISTRADOR.equals(rolText)) {
                lblInicialesUsuario.setText("AD");
                boxAvatar.setStyle("-fx-background-color: #1DB954; -fx-background-radius: 500; -fx-min-width: 35; -fx-min-height: 35;");
                lblRolUsuario.setStyle("-fx-text-fill: #1ED760; -fx-background-color: #0F2E1B; -fx-padding: 2 6; -fx-background-radius: 4; -fx-font-size: 10px;");
            } else {
                lblInicialesUsuario.setText("OP");
                boxAvatar.setStyle("-fx-background-color: #F59B23; -fx-background-radius: 500; -fx-min-width: 35; -fx-min-height: 35;");
                lblRolUsuario.setStyle("-fx-text-fill: #F59B23; -fx-background-color: #33240A; -fx-padding: 2 6; -fx-background-radius: 4; -fx-font-size: 10px;");

                lblEtiquetaConfiguracion.setVisible(false);
                lblEtiquetaConfiguracion.setManaged(false);
                btnNavTarifas.setVisible(false);
                btnNavTarifas.setManaged(false);
                btnNavUsuarios.setVisible(false);
                btnNavUsuarios.setManaged(false);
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
                stage.setX(event.getScreenX() - xOffset);
                stage.setY(event.getScreenY() - yOffset);
            });
        }
    }

    private void configurarCombosFijos() {
        cmbTransServicio.getItems().addAll(
                Transportadora.SERVICIO_ENVIO,
                Transportadora.SERVICIO_RECEPCION,
                Transportadora.SERVICIO_AMBOS
        );
        cmbTransServicio.setValue(Transportadora.SERVICIO_AMBOS);

        cmbUsuRol.getItems().addAll(Usuario.ADMINISTRADOR, Usuario.OPERADOR);
        cmbUsuRol.setValue(Usuario.OPERADOR);
    }

    private void configurarColumnasTablas() {
        // 1. Tabla Principal
        colId.setCellValueFactory(new PropertyValueFactory<>("id"));
        colCodigoSeguimiento.setCellValueFactory(new PropertyValueFactory<>("guia"));
        colTipoOperacion.setCellValueFactory(new PropertyValueFactory<>("tipo"));
        colRemitente.setCellValueFactory(new PropertyValueFactory<>("remitente"));
        colDestinatario.setCellValueFactory(new PropertyValueFactory<>("destinatario"));
        colEstado.setCellValueFactory(new PropertyValueFactory<>("estado"));
        colCostoTotal.setCellValueFactory(new PropertyValueFactory<>("costo"));
        tblOperaciones.setItems(listaOperaciones);

        // 2. Tabla Envíos
        colEnvId.setCellValueFactory(new PropertyValueFactory<>("id"));
        colEnvGuia.setCellValueFactory(new PropertyValueFactory<>("guia"));
        colEnvRemitente.setCellValueFactory(new PropertyValueFactory<>("remitente"));
        colEnvDestinatario.setCellValueFactory(new PropertyValueFactory<>("destinatario"));
        colEnvPeso.setCellValueFactory(new PropertyValueFactory<>("peso"));
        colEnvCosto.setCellValueFactory(new PropertyValueFactory<>("costo"));
        colEnvEstado.setCellValueFactory(new PropertyValueFactory<>("estado"));
        tblEnvios.setItems(listaEnvios);

        // 3. Tabla Paquetes
        colPaqId.setCellValueFactory(new PropertyValueFactory<>("id"));
        colPaqIdOperacion.setCellValueFactory(new PropertyValueFactory<>("idOperacion"));
        colPaqProducto.setCellValueFactory(new PropertyValueFactory<>("nombreProducto"));
        colPaqDescripcion.setCellValueFactory(new PropertyValueFactory<>("descripcion"));
        colPaqCantidad.setCellValueFactory(new PropertyValueFactory<>("cantidad"));
        tblPaquetes.setItems(listaPaquetes);

        // 4. Tabla Recepciones
        colRecId.setCellValueFactory(new PropertyValueFactory<>("id"));
        colRecGuia.setCellValueFactory(new PropertyValueFactory<>("guia"));
        colRecRemitente.setCellValueFactory(new PropertyValueFactory<>("remitente"));
        colRecDestinatario.setCellValueFactory(new PropertyValueFactory<>("destinatario"));
        colRecObservaciones.setCellValueFactory(new PropertyValueFactory<>("observaciones"));
        colRecEstado.setCellValueFactory(new PropertyValueFactory<>("estado"));
        tblRecepciones.setItems(listaRecepciones);

        // 5. Tablas Transportadoras y Tarifas
        colTransId.setCellValueFactory(new PropertyValueFactory<>("id"));
        colTransNombre.setCellValueFactory(new PropertyValueFactory<>("nombre"));
        colTransNit.setCellValueFactory(new PropertyValueFactory<>("nit"));
        colTransTelefono.setCellValueFactory(new PropertyValueFactory<>("telefonoContacto"));
        colTransDireccion.setCellValueFactory(new PropertyValueFactory<>("direccion"));
        colTransServicio.setCellValueFactory(new PropertyValueFactory<>("tipoServicio"));
        tblTransportadoras.setItems(listaTransportadoras);

        colTarId.setCellValueFactory(new PropertyValueFactory<>("id"));
        colTarIdTransportadora.setCellValueFactory(new PropertyValueFactory<>("idTransportadora"));
        colTarPesoMin.setCellValueFactory(new PropertyValueFactory<>("pesoMin"));
        colTarPesoMax.setCellValueFactory(new PropertyValueFactory<>("pesoMax"));
        colTarValor.setCellValueFactory(new PropertyValueFactory<>("valor"));
        tblTarifas.setItems(listaTarifas);

        // 6. Tabla Usuarios
        colUsuId.setCellValueFactory(new PropertyValueFactory<>("id"));
        colUsuNombre.setCellValueFactory(new PropertyValueFactory<>("nombre"));
        colUsuLogin.setCellValueFactory(new PropertyValueFactory<>("login"));
        colUsuTelefono.setCellValueFactory(new PropertyValueFactory<>("telefono"));
        colUsuEmail.setCellValueFactory(new PropertyValueFactory<>("email"));
        colUsuRol.setCellValueFactory(new PropertyValueFactory<>("rol"));
        colUsuActivo.setCellValueFactory(new PropertyValueFactory<>("activo"));
        tblUsuarios.setItems(listaUsuarios);
    }

    // =========================================================================
    // CARGA EN SEGUNDO PLANO EN PARALELO CON TASK Y EXECUTOR (A3)
    // =========================================================================

    @FXML
    public void cargarDatosDesdeDAO() {
        cargarTransportadorasAsync(false);
        cargarOperacionesAsync(false);
        cargarPaquetesAsync();
        cargarTarifasAsync();
        cargarUsuariosAsync();
    }

    private void cargarTransportadorasAsync(boolean sincronizarExcelDespues) {
        iniciarIndicadorCarga();
        long t0 = System.nanoTime();
        Task<List<Transportadora>> task = new Task<>() {
            @Override
            protected List<Transportadora> call() {
                return transportadoraDAO.listarTodos();
            }
        };
        task.setOnSucceeded(e -> {
            List<Transportadora> transportadorasBD = task.getValue();
            listaTransportadoras.setAll(transportadorasBD);

            cmbEnvioTransportadora.getItems().clear();
            cmbRecepcionTransportadora.getItems().clear();
            cmbTarifaTransportadora.getItems().clear();

            for (Transportadora t : transportadorasBD) {
                cmbTarifaTransportadora.getItems().add(t.getNombre());
                if (t.isActivo()) {
                    if (Transportadora.SERVICIO_ENVIO.equals(t.getTipoServicio())
                            || Transportadora.SERVICIO_AMBOS.equals(t.getTipoServicio())) {
                        cmbEnvioTransportadora.getItems().add(t.getNombre());
                    }
                    if (Transportadora.SERVICIO_RECEPCION.equals(t.getTipoServicio())
                            || Transportadora.SERVICIO_AMBOS.equals(t.getTipoServicio())) {
                        cmbRecepcionTransportadora.getItems().add(t.getNombre());
                    }
                }
            }
            lblTotalTransportadoras.setText(transportadorasBD.size() + " Activas");
            if (ConexionPostgresDatabase.DEBUG_TIEMPOS) {
                System.out.printf("[PERF] transportadoraDAO.listarTodos() completado en %.2f ms%n",
                        (System.nanoTime() - t0) / 1_000_000.0);
            }
            finalizarIndicadorCarga(null);
            if (sincronizarExcelDespues) {
                sincronizarExcelEnSegundoPlano(false);
            }
        });
        task.setOnFailed(e -> finalizarIndicadorCarga(null));
        DB_EXECUTOR.submit(task);
    }

    private void cargarOperacionesAsync(boolean sincronizarExcelDespues) {
        iniciarIndicadorCarga();
        long t0 = System.nanoTime();
        Task<List<Operacion>> task = new Task<>() {
            @Override
            protected List<Operacion> call() {
                return operacionDAO.listarTodos();
            }
        };
        task.setOnSucceeded(e -> {
            List<Operacion> operacionesBD = task.getValue();
            listaOperaciones.setAll(operacionesBD);

            listaEnvios.clear();
            listaRecepciones.clear();
            cmbPaqueteOperacion.getItems().clear();
            double ingresos = 0;

            for (Operacion op : operacionesBD) {
                cmbPaqueteOperacion.getItems().add(formatearOperacionParaCombo(op));

                if (Operacion.ENVIO.equals(op.getTipo())) {
                    listaEnvios.add(op);
                } else {
                    listaRecepciones.add(op);
                }
                if (op.getCosto() != null && !Operacion.CANCELADO.equals(op.getEstado())) {
                    ingresos += op.getCosto().doubleValue();
                }
            }

            lblTotalEnviosHoy.setText(String.valueOf(operacionesBD.size()));
            lblBadgeEnvios.setText(String.valueOf(listaEnvios.size()));

            lblIngresosTotales.setText(CalculadoraTarifaService.formatearDinero(BigDecimal.valueOf(ingresos)));
            actualizarEstadoBotonGuardarEnvio();

            if (ConexionPostgresDatabase.DEBUG_TIEMPOS) {
                System.out.printf("[PERF] operacionDAO.listarTodos() completado en %.2f ms%n",
                        (System.nanoTime() - t0) / 1_000_000.0);
            }
            finalizarIndicadorCarga(null);

            if (sincronizarExcelDespues) {
                sincronizarExcelEnSegundoPlano(false);
            }
        });
        task.setOnFailed(e -> finalizarIndicadorCarga(null));
        DB_EXECUTOR.submit(task);
    }

    private void cargarPaquetesAsync() {
        iniciarIndicadorCarga();
        long t0 = System.nanoTime();
        Task<List<Paquete>> task = new Task<>() {
            @Override
            protected List<Paquete> call() {
                return paqueteDAO.listarTodos();
            }
        };
        task.setOnSucceeded(e -> {
            List<Paquete> paquetesBD = task.getValue();
            listaPaquetes.setAll(paquetesBD);
            lblTotalPaquetes.setText(String.valueOf(paquetesBD.size()));
            if (ConexionPostgresDatabase.DEBUG_TIEMPOS) {
                System.out.printf("[PERF] paqueteDAO.listarTodos() completado en %.2f ms%n",
                        (System.nanoTime() - t0) / 1_000_000.0);
            }
            finalizarIndicadorCarga(null);
        });
        task.setOnFailed(e -> finalizarIndicadorCarga(null));
        DB_EXECUTOR.submit(task);
    }

    private void cargarTarifasAsync() {
        iniciarIndicadorCarga();
        long t0 = System.nanoTime();
        Task<List<Tarifa>> task = new Task<>() {
            @Override
            protected List<Tarifa> call() {
                return tarifaDAO.listarTodos();
            }
        };
        task.setOnSucceeded(e -> {
            cacheTarifasPorTransportadora.clear();
            listaTarifas.setAll(task.getValue());
            if (ConexionPostgresDatabase.DEBUG_TIEMPOS) {
                System.out.printf("[PERF] tarifaDAO.listarTodos() completado en %.2f ms%n",
                        (System.nanoTime() - t0) / 1_000_000.0);
            }
            finalizarIndicadorCarga(null);
            recalcularTarifaAutomatica(false);
        });
        task.setOnFailed(e -> finalizarIndicadorCarga(null));
        DB_EXECUTOR.submit(task);
    }

    private void cargarUsuariosAsync() {
        iniciarIndicadorCarga();
        long t0 = System.nanoTime();
        Task<List<Usuario>> task = new Task<>() {
            @Override
            protected List<Usuario> call() {
                return usuarioDAO.listarTodos();
            }
        };
        task.setOnSucceeded(e -> {
            listaUsuarios.setAll(task.getValue());
            if (ConexionPostgresDatabase.DEBUG_TIEMPOS) {
                System.out.printf("[PERF] usuarioDAO.listarTodos() completado en %.2f ms%n",
                        (System.nanoTime() - t0) / 1_000_000.0);
            }
            finalizarIndicadorCarga(null);
        });
        task.setOnFailed(e -> finalizarIndicadorCarga(null));
        DB_EXECUTOR.submit(task);
    }

    // =========================================================================
    // SINCRONIZACIÓN Y EXPORTACIÓN A EXCEL EN SEGUNDO PLANO (TAREA B5)
    // =========================================================================

    @FXML
    private void exportarExcelManual() {
        sincronizarExcelEnSegundoPlano(true);
    }

    private void sincronizarExcelEnSegundoPlano(boolean manual) {
        if (!sincronizandoExcel.compareAndSet(false, true)) {
            // Si ya hay una sincronización en curso, encolamos una pasada automática sin solapar
            pendienteReintentoExcel.set(true);
            return;
        }

        actualizarEstadoBotonesExcel(true);
        iniciarIndicadorCarga();

        Task<ResultadoExportacion> excelTask = new Task<>() {
            @Override
            protected ResultadoExportacion call() throws Exception {
                ResultadoExportacion res;
                do {
                    pendienteReintentoExcel.set(false);
                    res = ExportadorExcel.exportarDesdeBaseDeDatos();
                } while (pendienteReintentoExcel.get());
                return res;
            }
        };

        excelTask.setOnSucceeded(e -> {
            sincronizandoExcel.set(false);
            actualizarEstadoBotonesExcel(false);
            ResultadoExportacion res = excelTask.getValue();
            String msgBarra = "✓ Excel: " + res.getTotalHojasTransportadora() + " hojas (" + res.getTotalRegistros() + " registros)";
            finalizarIndicadorCarga(msgBarra);

            if (manual) {
                mostrarMensaje(
                        "Excel Actualizado",
                        "Se generaron " + res.getTotalHojasTransportadora() + " hojas de transportadoras (+ hoja Resumen) con "
                        + res.getTotalRegistros() + " registros en:\n" + res.getArchivo().getAbsolutePath()
                );
            }
        });

        excelTask.setOnFailed(e -> {
            sincronizandoExcel.set(false);
            actualizarEstadoBotonesExcel(false);
            finalizarIndicadorCarga("⚠ Error al actualizar Excel");
            Throwable ex = excelTask.getException();
            String msg = (ex != null && ex.getMessage() != null)
                    ? ex.getMessage()
                    : "Cierra el archivo de Excel e inténtalo de nuevo";
            mostrarMensaje("Archivo Excel en uso", msg);
        });

        DB_EXECUTOR.submit(excelTask);
    }

    private void actualizarEstadoBotonesExcel(boolean actualizando) {
        Button[] botonesExcel = {btnExcelPrincipal, btnExcelEnvios, btnExcelRecepcion};
        for (Button b : botonesExcel) {
            if (b != null) {
                b.setDisable(actualizando);
                b.setText(actualizando ? " Actualizando..." : " Actualizar Excel");
            }
        }
    }

    // =========================================================================
    // EJECUTOR GENÉRICO DE TAREAS DE ESCRITURA EN SEGUNDO PLANO (A3)
    // =========================================================================

    private void ejecutarEscrituraAsync(Runnable accionBD, Runnable alTerminarEnUI, String tituloError) {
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
            if (alTerminarEnUI != null) {
                alTerminarEnUI.run();
            }
        });
        task.setOnFailed(e -> {
            finalizarIndicadorCarga(null);
            Throwable ex = task.getException();
            mostrarMensaje(tituloError, ex != null ? ex.getMessage() : "Error en la operación");
        });
        DB_EXECUTOR.submit(task);
    }

    // --- NAVEGACIÓN MENÚ LATERAL ---
    private void cambiarVista(VBox vistaActiva, Button botonActivo) {
        VBox[] vistas = {vistaPrincipal, vistaEnvios, vistaPaquetes, vistaRecepcion, vistaTarifas, vistaUsuarios};
        for (VBox v : vistas) {
            boolean mostrar = (v == vistaActiva);
            v.setVisible(mostrar);
            v.setManaged(mostrar);
        }

        Button[] botones = {btnNavPrincipal, btnNavEnvios, btnNavPaquetes, btnNavRecepcion, btnNavTarifas, btnNavUsuarios};
        for (Button b : botones) {
            b.getStyleClass().remove("nav-btn-active");
        }
        botonActivo.getStyleClass().add("nav-btn-active");
    }

    @FXML private void mostrarVistaPrincipal() { cambiarVista(vistaPrincipal, btnNavPrincipal); }
    @FXML private void mostrarVistaEnvios() { cambiarVista(vistaEnvios, btnNavEnvios); }
    @FXML private void mostrarVistaPaquetes() { cambiarVista(vistaPaquetes, btnNavPaquetes); }
    @FXML private void mostrarVistaRecepcion() { cambiarVista(vistaRecepcion, btnNavRecepcion); }
    @FXML private void mostrarVistaTarifas() { cambiarVista(vistaTarifas, btnNavTarifas); }
    @FXML private void mostrarVistaUsuarios() { cambiarVista(vistaUsuarios, btnNavUsuarios); }

    // --- 1. ACCIONES PANEL PRINCIPAL ---
    @FXML
    private void entregarOperacionPrincipal() {
        Operacion op = tblOperaciones.getSelectionModel().getSelectedItem();
        if (op != null) {
            op.setEstado(Operacion.ENTREGADO);
            ejecutarEscrituraAsync(
                    () -> operacionDAO.actualizar(op),
                    () -> cargarOperacionesAsync(true),
                    "Error al actualizar operación"
            );
        }
    }

    @FXML
    private void cancelarOperacionPrincipal() {
        Operacion op = tblOperaciones.getSelectionModel().getSelectedItem();
        if (op != null) {
            op.setEstado(Operacion.CANCELADO);
            ejecutarEscrituraAsync(
                    () -> operacionDAO.actualizar(op),
                    () -> cargarOperacionesAsync(true),
                    "Error al cancelar operación"
            );
        }
    }

    @FXML
    private void eliminarOperacionPrincipal() {
        Operacion op = tblOperaciones.getSelectionModel().getSelectedItem();
        if (op != null) {
            int id = op.getId();
            ejecutarEscrituraAsync(
                    () -> operacionDAO.eliminar(id),
                    () -> {
                        cargarOperacionesAsync(true);
                        cargarPaquetesAsync();
                    },
                    "Error al eliminar operación"
            );
        }
    }

    // --- 2. ACCIONES Y CÁLCULO AUTOMÁTICO DE ENVÍOS ---

    private void configurarFormularioEnvio() {
        debounceCalculoEnvio = new PauseTransition(Duration.millis(300));
        debounceCalculoEnvio.setOnFinished(e -> recalcularTarifaAutomatica(false));

        // TextFormatter que restringe dígitos, un separador, máx 2 decimales y unidades (kg / g)
        txtEnvioPeso.setTextFormatter(new TextFormatter<>(ParserPeso.crearFiltroPeso(this::mostrarErrorPesoEnvio)));

        // Al perder el foco, normalizar el texto ("1.5" -> "1,5", "4 kg" -> "4", "500 g" -> "0,5")
        txtEnvioPeso.focusedProperty().addListener((obs, oldFocused, newFocused) -> {
            if (!newFocused) {
                normalizarCampoPesoAlPerderFoco();
            }
        });

        // Al cambiar la transportadora, cargar sus tarifas una sola vez en segundo plano y recalcular
        cmbEnvioTransportadora.valueProperty().addListener((obs, oldVal, newVal) -> {
            Transportadora t = buscarTransportadoraPorNombre(newVal);
            if (t != null) {
                asegurarTarifasDeTransportadoraAsync(t.getId(), () -> recalcularTarifaAutomatica(false));
            } else {
                recalcularTarifaAutomatica(false);
            }
        });

        // Debounce de ~300 ms al escribir peso o dimensiones
        txtEnvioPeso.textProperty().addListener((obs, oldVal, newVal) -> {
            if (!ignorarEventosPeso) {
                programarRecalculoConDebounce();
            }
        });
        if (txtEnvioLargo != null) {
            txtEnvioLargo.textProperty().addListener((obs, o, n) -> programarRecalculoConDebounce());
            txtEnvioAncho.textProperty().addListener((obs, o, n) -> programarRecalculoConDebounce());
            txtEnvioAlto.textProperty().addListener((obs, o, n) -> programarRecalculoConDebounce());
        }

        // Validar habilitación de "Guardar Envío" al editar guía, remitente o destinatario
        txtEnvioGuia.textProperty().addListener((obs, o, n) -> actualizarEstadoBotonGuardarEnvio());
        txtEnvioRemitente.textProperty().addListener((obs, o, n) -> actualizarEstadoBotonGuardarEnvio());
        txtEnvioDestinatario.textProperty().addListener((obs, o, n) -> actualizarEstadoBotonGuardarEnvio());

        reiniciarVistaCalculoEnvio();
    }

    private void programarRecalculoConDebounce() {
        ultimoCalculoValido = null;
        actualizarEstadoBotonGuardarEnvio();
        debounceCalculoEnvio.playFromStart();
    }

    private void normalizarCampoPesoAlPerderFoco() {
        String texto = txtEnvioPeso.getText();
        if (texto == null || texto.isBlank()) {
            return;
        }
        try {
            String normalizado = ParserPeso.normalizarTexto(texto);
            if (!normalizado.equals(texto)) {
                ignorarEventosPeso = true;
                txtEnvioPeso.setText(normalizado);
                ignorarEventosPeso = false;
            }
            ocultarErrorPesoEnvio();
            recalcularTarifaAutomatica(false);
        } catch (IllegalArgumentException ex) {
            mostrarErrorPesoEnvio(ex.getMessage());
            reiniciarVistaCalculoEnvio();
        }
    }

    private void asegurarTarifasDeTransportadoraAsync(int idTransportadora, Runnable alTenerTarifas) {
        if (cacheTarifasPorTransportadora.containsKey(idTransportadora)) {
            if (alTenerTarifas != null) {
                alTenerTarifas.run();
            }
            return;
        }

        txtEnvioCosto.setText("Calculando...");
        iniciarIndicadorCarga();
        Task<List<Tarifa>> task = new Task<>() {
            @Override
            protected List<Tarifa> call() {
                return tarifaDAO.listarPorTransportadora(idTransportadora);
            }
        };
        task.setOnSucceeded(e -> {
            finalizarIndicadorCarga(null);
            cacheTarifasPorTransportadora.put(idTransportadora, task.getValue());
            if (alTenerTarifas != null) {
                alTenerTarifas.run();
            }
        });
        task.setOnFailed(e -> {
            finalizarIndicadorCarga(null);
            reiniciarVistaCalculoEnvio();
        });
        DB_EXECUTOR.submit(task);
    }

    @FXML
    private void calcularTarifaEnvio() {
        if (debounceCalculoEnvio != null) {
            debounceCalculoEnvio.stop();
        }
        normalizarCampoPesoAlPerderFoco();
        recalcularTarifaAutomatica(true);
    }

    private void recalcularTarifaAutomatica(boolean forzadoPorBoton) {
        ultimoCalculoValido = null;
        String textoPeso = txtEnvioPeso.getText();

        if (textoPeso == null || textoPeso.isBlank()) {
            if (forzadoPorBoton) {
                mostrarErrorPesoEnvio(ParserPeso.MSG_VACIO);
            } else {
                ocultarErrorPesoEnvio();
            }
            reiniciarVistaCalculoEnvio();
            return;
        }

        BigDecimal pesoReal;
        try {
            pesoReal = ParserPeso.parsearKg(textoPeso);
            ocultarErrorPesoEnvio();
        } catch (IllegalArgumentException ex) {
            mostrarErrorPesoEnvio(ex.getMessage());
            reiniciarVistaCalculoEnvio();
            return;
        }

        BigDecimal[] dimensiones;
        try {
            dimensiones = leerDimensionesOpcionales();
        } catch (IllegalArgumentException ex) {
            mostrarErrorPesoEnvio(ex.getMessage());
            reiniciarVistaCalculoEnvio();
            return;
        }

        Transportadora t = buscarTransportadoraPorNombre(cmbEnvioTransportadora.getValue());
        if (t == null) {
            reiniciarVistaCalculoEnvio();
            return;
        }

        List<Tarifa> tarifas = cacheTarifasPorTransportadora.get(t.getId());
        if (tarifas == null) {
            asegurarTarifasDeTransportadoraAsync(t.getId(), () -> recalcularTarifaAutomatica(forzadoPorBoton));
            return;
        }

        try {
            ResultadoCalculoTarifa res = calculadoraTarifaService.calcular(
                    pesoReal, dimensiones[0], dimensiones[1], dimensiones[2], tarifas);
            ultimoCalculoValido = res;
            ocultarErrorPesoEnvio();
            txtEnvioCosto.setText(CalculadoraTarifaService.formatearDinero(res.getCostoTotal()));
            if (lblResumenTarifaEnvio != null) {
                lblResumenTarifaEnvio.setText(CalculadoraTarifaService.formatearResumenDesglose(res));
            }
        } catch (IllegalArgumentException ex) {
            mostrarErrorPesoEnvio(ex.getMessage());
            reiniciarVistaCalculoEnvio();
        }

        actualizarEstadoBotonGuardarEnvio();
    }

    private BigDecimal[] leerDimensionesOpcionales() {
        String sLargo = txtEnvioLargo != null && txtEnvioLargo.getText() != null ? txtEnvioLargo.getText().trim() : "";
        String sAncho = txtEnvioAncho != null && txtEnvioAncho.getText() != null ? txtEnvioAncho.getText().trim() : "";
        String sAlto = txtEnvioAlto != null && txtEnvioAlto.getText() != null ? txtEnvioAlto.getText().trim() : "";

        if (sLargo.isEmpty() && sAncho.isEmpty() && sAlto.isEmpty()) {
            return new BigDecimal[]{null, null, null};
        }
        if (sLargo.isEmpty() || sAncho.isEmpty() || sAlto.isEmpty()) {
            throw new IllegalArgumentException("Completa largo, ancho y alto en cm o déjalos vacíos");
        }
        try {
            BigDecimal largo = new BigDecimal(sLargo.replace(',', '.'));
            BigDecimal ancho = new BigDecimal(sAncho.replace(',', '.'));
            BigDecimal alto = new BigDecimal(sAlto.replace(',', '.'));
            if (largo.compareTo(BigDecimal.ZERO) <= 0
                    || ancho.compareTo(BigDecimal.ZERO) <= 0
                    || alto.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Las dimensiones deben ser mayores que 0 cm");
            }
            return new BigDecimal[]{largo, ancho, alto};
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Dimensiones inválidas: usa números en cm");
        }
    }

    private void mostrarErrorPesoEnvio(String mensaje) {
        if (lblErrorPesoEnvio != null) {
            lblErrorPesoEnvio.setText(mensaje);
            lblErrorPesoEnvio.setVisible(true);
            lblErrorPesoEnvio.setManaged(true);
        }
    }

    private void ocultarErrorPesoEnvio() {
        if (lblErrorPesoEnvio != null) {
            lblErrorPesoEnvio.setText("");
            lblErrorPesoEnvio.setVisible(false);
            lblErrorPesoEnvio.setManaged(false);
        }
    }

    private void reiniciarVistaCalculoEnvio() {
        ultimoCalculoValido = null;
        if (txtEnvioCosto != null) {
            txtEnvioCosto.setText("-");
        }
        if (lblResumenTarifaEnvio != null) {
            lblResumenTarifaEnvio.setText("Peso facturable: - | Flete: - | Seguro: - | Total: -");
        }
        actualizarEstadoBotonGuardarEnvio();
    }

    private boolean esGuiaUnicaParaEnvio(int idTransportadora, String guia) {
        if (guia == null || guia.isBlank()) {
            return false;
        }
        for (Operacion op : listaOperaciones) {
            if (envioEditando != null && op.getId() == envioEditando.getId()) {
                continue;
            }
            if (op.getIdTransportadora() == idTransportadora
                    && Operacion.ENVIO.equals(op.getTipo())
                    && guia.equalsIgnoreCase(op.getGuia())) {
                return false;
            }
        }
        return true;
    }

    private void actualizarEstadoBotonGuardarEnvio() {
        if (btnGuardarEnvio == null) {
            return;
        }
        Transportadora t = buscarTransportadoraPorNombre(cmbEnvioTransportadora.getValue());
        String guia = txtEnvioGuia.getText() != null ? txtEnvioGuia.getText().trim() : "";
        String remitente = txtEnvioRemitente.getText() != null ? txtEnvioRemitente.getText().trim() : "";
        String destinatario = txtEnvioDestinatario.getText() != null ? txtEnvioDestinatario.getText().trim() : "";

        boolean guiaValida = t != null && !guia.isEmpty() && esGuiaUnicaParaEnvio(t.getId(), guia);
        boolean valido = t != null
                && guiaValida
                && !remitente.isEmpty()
                && !destinatario.isEmpty()
                && ultimoCalculoValido != null;

        btnGuardarEnvio.setDisable(!valido);
    }

    @FXML
    private void guardarEnvio() {
        Transportadora t = buscarTransportadoraPorNombre(cmbEnvioTransportadora.getValue());
        if (t == null) {
            mostrarErrorPesoEnvio("Seleccione una transportadora");
            return;
        }

        String guia = txtEnvioGuia.getText() != null ? txtEnvioGuia.getText().trim() : "";
        String remitente = txtEnvioRemitente.getText() != null ? txtEnvioRemitente.getText().trim() : "";
        String destinatario = txtEnvioDestinatario.getText() != null ? txtEnvioDestinatario.getText().trim() : "";
        String obs = txtEnvioObservaciones.getText() != null ? txtEnvioObservaciones.getText().trim() : "";

        if (guia.isEmpty() || !esGuiaUnicaParaEnvio(t.getId(), guia)) {
            mostrarErrorPesoEnvio("El número de guía es obligatorio y no debe repetirse para esta transportadora");
            return;
        }
        if (remitente.isEmpty() || destinatario.isEmpty()) {
            mostrarErrorPesoEnvio("Remitente y destinatario son obligatorios");
            return;
        }

        // Volver a calcular en la capa de servicios con los datos finales (sin confiar en el campo de texto)
        BigDecimal pesoReal;
        BigDecimal[] dimensiones;
        ResultadoCalculoTarifa resultadoFinal;
        try {
            pesoReal = ParserPeso.parsearKg(txtEnvioPeso.getText());
            dimensiones = leerDimensionesOpcionales();
            List<Tarifa> tarifas = cacheTarifasPorTransportadora.get(t.getId());
            resultadoFinal = calculadoraTarifaService.calcular(
                    pesoReal, dimensiones[0], dimensiones[1], dimensiones[2], tarifas);

            // Normalizar el texto en el campo de peso
            ignorarEventosPeso = true;
            txtEnvioPeso.setText(ParserPeso.formatearKg(pesoReal));
            ignorarEventosPeso = false;
        } catch (IllegalArgumentException ex) {
            mostrarErrorPesoEnvio(ex.getMessage());
            actualizarEstadoBotonGuardarEnvio();
            return;
        }

        BigDecimal pesoNormalizado = resultadoFinal.getPesoRealKg();
        BigDecimal costoCalculado = resultadoFinal.getCostoTotal();
        int idUsuario = obtenerIdUsuarioActual();
        Operacion editando = envioEditando;

        ejecutarEscrituraAsync(() -> {
            if (editando == null) {
                Operacion op = new Operacion();
                op.setIdTransportadora(t.getId());
                op.setIdUsuario(idUsuario);
                op.setTipo(Operacion.ENVIO);
                op.setGuia(guia);
                op.setRemitente(remitente);
                op.setDestinatario(destinatario);
                op.setPeso(pesoNormalizado);
                op.setCosto(costoCalculado);
                op.setObservaciones(obs);
                operacionDAO.insertar(op);
            } else {
                editando.setIdTransportadora(t.getId());
                editando.setGuia(guia);
                editando.setRemitente(remitente);
                editando.setDestinatario(destinatario);
                editando.setPeso(pesoNormalizado);
                editando.setCosto(costoCalculado);
                editando.setObservaciones(obs);
                operacionDAO.actualizar(editando);
            }
        }, () -> {
            limpiarCamposEnvio();
            cargarOperacionesAsync(true);
        }, "Error al guardar envío");
    }

    @FXML
    private void cargarEnvioSeleccionado() {
        Operacion op = tblEnvios.getSelectionModel().getSelectedItem();
        if (op != null) {
            envioEditando = op;
            cmbEnvioTransportadora.setValue(obtenerNombreTransportadora(op.getIdTransportadora()));
            txtEnvioGuia.setText(op.getGuia());
            txtEnvioRemitente.setText(op.getRemitente());
            txtEnvioDestinatario.setText(op.getDestinatario());
            ignorarEventosPeso = true;
            txtEnvioPeso.setText(op.getPeso() != null ? ParserPeso.formatearKg(op.getPeso()) : "");
            ignorarEventosPeso = false;
            txtEnvioObservaciones.setText(op.getObservaciones() != null ? op.getObservaciones() : "");
            if (txtEnvioLargo != null) {
                txtEnvioLargo.clear();
                txtEnvioAncho.clear();
                txtEnvioAlto.clear();
            }
            recalcularTarifaAutomatica(false);
        }
    }

    @FXML
    private void limpiarCamposEnvio() {
        envioEditando = null;
        txtEnvioGuia.clear();
        txtEnvioRemitente.clear();
        txtEnvioDestinatario.clear();
        ignorarEventosPeso = true;
        txtEnvioPeso.clear();
        ignorarEventosPeso = false;
        txtEnvioObservaciones.clear();
        if (txtEnvioLargo != null) {
            txtEnvioLargo.clear();
            txtEnvioAncho.clear();
            txtEnvioAlto.clear();
        }
        ocultarErrorPesoEnvio();
        reiniciarVistaCalculoEnvio();
    }

    @FXML
    private void entregarEnvioSeleccionado() {
        Operacion op = tblEnvios.getSelectionModel().getSelectedItem();
        if (op != null) {
            op.setEstado(Operacion.ENTREGADO);
            ejecutarEscrituraAsync(
                    () -> operacionDAO.actualizar(op),
                    () -> cargarOperacionesAsync(true),
                    "Error al actualizar envío"
            );
        }
    }

    @FXML
    private void cancelarEnvioSeleccionado() {
        Operacion op = tblEnvios.getSelectionModel().getSelectedItem();
        if (op != null) {
            op.setEstado(Operacion.CANCELADO);
            ejecutarEscrituraAsync(
                    () -> operacionDAO.actualizar(op),
                    () -> cargarOperacionesAsync(true),
                    "Error al cancelar envío"
            );
        }
    }

    @FXML
    private void eliminarEnvioSeleccionado() {
        Operacion op = tblEnvios.getSelectionModel().getSelectedItem();
        if (op != null) {
            int id = op.getId();
            ejecutarEscrituraAsync(
                    () -> operacionDAO.eliminar(id),
                    () -> {
                        cargarOperacionesAsync(true);
                        cargarPaquetesAsync();
                    },
                    "Error al eliminar envío"
            );
        }
    }

    // --- 3. ACCIONES DE PAQUETES ---
    @FXML
    private void guardarPaquete() {
        try {
            Operacion op = buscarOperacionPorTextoCombo(cmbPaqueteOperacion.getValue());
            int cantidad = Integer.parseInt(txtPaqueteCantidad.getText().trim());
            String producto = txtPaqueteProducto.getText().trim();
            String desc = txtPaqueteDescripcion.getText().trim();
            Paquete editando = paqueteEditando;

            if (editando == null && op == null) {
                mostrarMensaje("Guía requerida", "Seleccione una operación/guía.");
                return;
            }

            ejecutarEscrituraAsync(() -> {
                if (editando == null) {
                    Paquete p = new Paquete();
                    p.setIdOperacion(op.getId());
                    p.setNombreProducto(producto);
                    p.setCantidad(cantidad);
                    p.setDescripcion(desc);
                    paqueteDAO.insertar(p);
                } else {
                    if (op != null) {
                        editando.setIdOperacion(op.getId());
                    }
                    editando.setNombreProducto(producto);
                    editando.setCantidad(cantidad);
                    editando.setDescripcion(desc);
                    paqueteDAO.actualizar(editando);
                }
            }, () -> {
                limpiarCamposPaquete();
                cargarPaquetesAsync();
            }, "Error al guardar paquete");
        } catch (Exception e) {
            mostrarMensaje("Error al guardar paquete", "Seleccione una guía y complete los datos: " + e.getMessage());
        }
    }

    @FXML
    private void cargarPaqueteSeleccionado() {
        Paquete p = tblPaquetes.getSelectionModel().getSelectedItem();
        if (p != null) {
            paqueteEditando = p;
            txtPaqueteProducto.setText(p.getNombreProducto());
            txtPaqueteCantidad.setText(String.valueOf(p.getCantidad()));
            txtPaqueteDescripcion.setText(p.getDescripcion() != null ? p.getDescripcion() : "");
            for (Operacion op : listaOperaciones) {
                if (op.getId() == p.getIdOperacion()) {
                    cmbPaqueteOperacion.setValue(formatearOperacionParaCombo(op));
                    break;
                }
            }
        }
    }

    @FXML
    private void limpiarCamposPaquete() {
        paqueteEditando = null;
        txtPaqueteProducto.clear();
        txtPaqueteCantidad.setText("1");
        txtPaqueteDescripcion.clear();
    }

    @FXML
    private void filtrarPaquetesPorGuia() {
        Operacion op = buscarOperacionPorTextoCombo(cmbPaqueteOperacion.getValue());
        if (op == null) {
            mostrarMensaje("Seleccione una guía", "Elija primero una guía en el desplegable superior.");
            return;
        }
        int idOp = op.getId();
        iniciarIndicadorCarga();
        Task<List<Paquete>> task = new Task<>() {
            @Override
            protected List<Paquete> call() {
                return paqueteDAO.listarPorOperacion(idOp);
            }
        };
        task.setOnSucceeded(e -> {
            finalizarIndicadorCarga(null);
            listaPaquetes.setAll(task.getValue());
        });
        task.setOnFailed(e -> finalizarIndicadorCarga(null));
        DB_EXECUTOR.submit(task);
    }

    @FXML
    private void verTodosLosPaquetes() {
        cargarPaquetesAsync();
    }

    @FXML
    private void eliminarPaqueteSeleccionado() {
        Paquete p = tblPaquetes.getSelectionModel().getSelectedItem();
        if (p != null) {
            int id = p.getId();
            ejecutarEscrituraAsync(
                    () -> paqueteDAO.eliminar(id),
                    this::cargarPaquetesAsync,
                    "Error al eliminar paquete"
            );
        }
    }

    // --- 4. ACCIONES DE RECEPCIÓN Y ENTREGA ---
    @FXML
    private void guardarRecepcion() {
        Transportadora t = buscarTransportadoraPorNombre(cmbRecepcionTransportadora.getValue());
        if (t == null) {
            mostrarMensaje("Transportadora requerida", "Seleccione una transportadora.");
            return;
        }
        String guia = txtRecepcionGuia.getText().trim();
        String remitente = txtRecepcionRemitente.getText().trim();
        String destinatario = txtRecepcionDestinatario.getText().trim();
        String obs = txtRecepcionObservaciones.getText().trim();
        int idUsuario = obtenerIdUsuarioActual();
        Operacion editando = recepcionEditando;

        ejecutarEscrituraAsync(() -> {
            if (editando == null) {
                Operacion op = new Operacion();
                op.setIdTransportadora(t.getId());
                op.setIdUsuario(idUsuario);
                op.setTipo(Operacion.RECEPCION);
                op.setGuia(guia);
                op.setRemitente(remitente);
                op.setDestinatario(destinatario);
                op.setObservaciones(obs);
                operacionDAO.insertar(op);
            } else {
                editando.setIdTransportadora(t.getId());
                editando.setGuia(guia);
                editando.setRemitente(remitente);
                editando.setDestinatario(destinatario);
                editando.setObservaciones(obs);
                operacionDAO.actualizar(editando);
            }
        }, () -> {
            limpiarCamposRecepcion();
            cargarOperacionesAsync(true);
        }, "Error al guardar recepción");
    }

    @FXML
    private void cargarRecepcionSeleccionada() {
        Operacion op = tblRecepciones.getSelectionModel().getSelectedItem();
        if (op != null) {
            recepcionEditando = op;
            cmbRecepcionTransportadora.setValue(obtenerNombreTransportadora(op.getIdTransportadora()));
            txtRecepcionGuia.setText(op.getGuia());
            txtRecepcionRemitente.setText(op.getRemitente());
            txtRecepcionDestinatario.setText(op.getDestinatario());
            txtRecepcionObservaciones.setText(op.getObservaciones() != null ? op.getObservaciones() : "");
        }
    }

    @FXML
    private void limpiarCamposRecepcion() {
        recepcionEditando = null;
        txtRecepcionGuia.clear();
        txtRecepcionRemitente.clear();
        txtRecepcionDestinatario.clear();
        txtRecepcionObservaciones.clear();
    }

    @FXML
    private void entregarRecepcionSeleccionada() {
        Operacion op = tblRecepciones.getSelectionModel().getSelectedItem();
        if (op != null) {
            op.setEstado(Operacion.ENTREGADO);
            ejecutarEscrituraAsync(
                    () -> operacionDAO.actualizar(op),
                    () -> cargarOperacionesAsync(true),
                    "Error al actualizar recepción"
            );
        }
    }

    @FXML
    private void cancelarRecepcionSeleccionada() {
        Operacion op = tblRecepciones.getSelectionModel().getSelectedItem();
        if (op != null) {
            op.setEstado(Operacion.CANCELADO);
            ejecutarEscrituraAsync(
                    () -> operacionDAO.actualizar(op),
                    () -> cargarOperacionesAsync(true),
                    "Error al cancelar recepción"
            );
        }
    }

    @FXML
    private void eliminarRecepcionSeleccionada() {
        Operacion op = tblRecepciones.getSelectionModel().getSelectedItem();
        if (op != null) {
            int id = op.getId();
            ejecutarEscrituraAsync(
                    () -> operacionDAO.eliminar(id),
                    () -> {
                        cargarOperacionesAsync(true);
                        cargarPaquetesAsync();
                    },
                    "Error al eliminar recepción"
            );
        }
    }

    // --- 5. ACCIONES DE TRANSPORTADORAS Y TARIFAS ---
    @FXML
    private void guardarTransportadora() {
        String nombre = txtTransNombre.getText().trim();
        String nit = txtTransNit.getText().trim();
        String tel = txtTransTelefono.getText().trim();
        String dir = txtTransDireccion.getText().trim();
        String servicio = cmbTransServicio.getValue();
        Transportadora editando = transportadoraEditando;

        ejecutarEscrituraAsync(() -> {
            if (editando == null) {
                Transportadora t = new Transportadora();
                t.setNombre(nombre);
                t.setNit(nit);
                t.setTelefonoContacto(tel);
                t.setDireccion(dir);
                t.setTipoServicio(servicio);
                t.setActivo(true);
                transportadoraDAO.insertar(t);
            } else {
                editando.setNombre(nombre);
                editando.setNit(nit);
                editando.setTelefonoContacto(tel);
                editando.setDireccion(dir);
                editando.setTipoServicio(servicio);
                transportadoraDAO.actualizar(editando);
            }
        }, () -> {
            limpiarCamposTransportadora();
            cargarTransportadorasAsync(true);
        }, "Error al guardar transportadora");
    }

    @FXML
    private void cargarTransportadoraSeleccionada() {
        Transportadora t = tblTransportadoras.getSelectionModel().getSelectedItem();
        if (t != null) {
            transportadoraEditando = t;
            txtTransNombre.setText(t.getNombre());
            txtTransNit.setText(t.getNit() != null ? t.getNit() : "");
            txtTransTelefono.setText(t.getTelefonoContacto() != null ? t.getTelefonoContacto() : "");
            txtTransDireccion.setText(t.getDireccion() != null ? t.getDireccion() : "");
            cmbTransServicio.setValue(t.getTipoServicio());
        }
    }

    @FXML
    private void limpiarCamposTransportadora() {
        transportadoraEditando = null;
        txtTransNombre.clear();
        txtTransNit.clear();
        txtTransTelefono.clear();
        txtTransDireccion.clear();
        cmbTransServicio.setValue(Transportadora.SERVICIO_AMBOS);
    }

    @FXML
    private void eliminarTransportadoraSeleccionada() {
        Transportadora t = tblTransportadoras.getSelectionModel().getSelectedItem();
        if (t != null) {
            int id = t.getId();
            ejecutarEscrituraAsync(
                    () -> transportadoraDAO.eliminar(id),
                    () -> cargarTransportadorasAsync(true),
                    "No se puede eliminar (tiene operaciones asociadas)"
            );
        }
    }

    @FXML
    private void guardarTarifa() {
        try {
            Transportadora t = buscarTransportadoraPorNombre(cmbTarifaTransportadora.getValue());
            if (t == null) {
                mostrarMensaje("Transportadora requerida", "Seleccione una transportadora.");
                return;
            }
            BigDecimal pesoMin = new BigDecimal(txtTarifaPesoMin.getText().trim());
            BigDecimal pesoMax = new BigDecimal(txtTarifaPesoMax.getText().trim());
            BigDecimal valor = new BigDecimal(txtTarifaValor.getText().trim());
            Tarifa editando = tarifaEditando;

            ejecutarEscrituraAsync(() -> {
                if (editando == null) {
                    Tarifa tarifa = new Tarifa();
                    tarifa.setIdTransportadora(t.getId());
                    tarifa.setPesoMin(pesoMin);
                    tarifa.setPesoMax(pesoMax);
                    tarifa.setValor(valor);
                    tarifaDAO.insertar(tarifa);
                } else {
                    editando.setIdTransportadora(t.getId());
                    editando.setPesoMin(pesoMin);
                    editando.setPesoMax(pesoMax);
                    editando.setValor(valor);
                    tarifaDAO.actualizar(editando);
                }
            }, () -> {
                limpiarCamposTarifa();
                cargarTarifasAsync();
            }, "Error al guardar tarifa");
        } catch (Exception e) {
            mostrarMensaje("Error al guardar tarifa", e.getMessage());
        }
    }

    @FXML
    private void cargarTarifaSeleccionada() {
        Tarifa t = tblTarifas.getSelectionModel().getSelectedItem();
        if (t != null) {
            tarifaEditando = t;
            cmbTarifaTransportadora.setValue(obtenerNombreTransportadora(t.getIdTransportadora()));
            txtTarifaPesoMin.setText(t.getPesoMin().toPlainString());
            txtTarifaPesoMax.setText(t.getPesoMax().toPlainString());
            txtTarifaValor.setText(t.getValor().toPlainString());
        }
    }

    @FXML
    private void limpiarCamposTarifa() {
        tarifaEditando = null;
        txtTarifaPesoMin.clear();
        txtTarifaPesoMax.clear();
        txtTarifaValor.clear();
    }

    @FXML
    private void eliminarTarifaSeleccionada() {
        Tarifa t = tblTarifas.getSelectionModel().getSelectedItem();
        if (t != null) {
            int id = t.getId();
            ejecutarEscrituraAsync(
                    () -> tarifaDAO.eliminar(id),
                    this::cargarTarifasAsync,
                    "Error al eliminar tarifa"
            );
        }
    }

    // --- 6. ACCIONES DE USUARIOS ---
    @FXML
    private void guardarUsuario() {
        String nombre = txtUsuNombre.getText().trim();
        String login = txtUsuLogin.getText().trim();
        String pass = txtUsuContrasena.getText();
        String tel = txtUsuTelefono.getText().trim();
        String email = txtUsuEmail.getText().trim();
        String rol = cmbUsuRol.getValue();
        Usuario editando = usuarioEditando;

        ejecutarEscrituraAsync(() -> {
            if (editando == null) {
                Usuario u = new Usuario();
                u.setNombre(nombre);
                u.setLogin(login);
                u.setContrasena(pass);
                u.setTelefono(tel);
                u.setEmail(email);
                u.setRol(rol);
                u.setActivo(true);
                usuarioDAO.insertar(u);
            } else {
                editando.setNombre(nombre);
                editando.setLogin(login);
                editando.setContrasena(pass);
                editando.setTelefono(tel);
                editando.setEmail(email);
                editando.setRol(rol);
                usuarioDAO.actualizar(editando);
            }
        }, () -> {
            limpiarCamposUsuario();
            cargarUsuariosAsync();
        }, "Error al guardar usuario");
    }

    @FXML
    private void cargarUsuarioSeleccionado() {
        Usuario u = tblUsuarios.getSelectionModel().getSelectedItem();
        if (u != null) {
            usuarioEditando = u;
            txtUsuNombre.setText(u.getNombre());
            txtUsuLogin.setText(u.getLogin());
            txtUsuContrasena.setText(u.getContrasena());
            txtUsuTelefono.setText(u.getTelefono() != null ? u.getTelefono() : "");
            txtUsuEmail.setText(u.getEmail() != null ? u.getEmail() : "");
            cmbUsuRol.setValue(u.getRol());
        }
    }

    @FXML
    private void limpiarCamposUsuario() {
        usuarioEditando = null;
        txtUsuNombre.clear();
        txtUsuLogin.clear();
        txtUsuContrasena.clear();
        txtUsuTelefono.clear();
        txtUsuEmail.clear();
        cmbUsuRol.setValue(Usuario.OPERADOR);
    }

    @FXML
    private void cambiarEstadoUsuarioSeleccionado() {
        Usuario u = tblUsuarios.getSelectionModel().getSelectedItem();
        if (u != null) {
            u.setActivo(!u.isActivo());
            ejecutarEscrituraAsync(
                    () -> usuarioDAO.actualizar(u),
                    this::cargarUsuariosAsync,
                    "Error al cambiar estado del usuario"
            );
        }
    }

    @FXML
    private void eliminarUsuarioSeleccionado() {
        Usuario u = tblUsuarios.getSelectionModel().getSelectedItem();
        if (u != null) {
            int id = u.getId();
            ejecutarEscrituraAsync(
                    () -> usuarioDAO.eliminar(id),
                    this::cargarUsuariosAsync,
                    "No se puede eliminar (tiene historial de operaciones)"
            );
        }
    }

    // --- MÉTODOS AUXILIARES BÁSICOS (POO) ---
    private String formatearOperacionParaCombo(Operacion op) {
        String guia = op.getGuia() != null ? op.getGuia().trim() : "";
        String destinatario = op.getDestinatario() != null ? op.getDestinatario().trim() : "";
        if (guia.toUpperCase().startsWith("DEMO-") || guia.toUpperCase().contains("DEMO")) {
            return op.getTipo() + " - (" + destinatario + ")";
        } else {
            return "Guía " + guia + " - (" + destinatario + ")";
        }
    }

    private Operacion buscarOperacionPorTextoCombo(String textoCombo) {
        if (textoCombo == null) return null;
        for (Operacion op : listaOperaciones) {
            if (formatearOperacionParaCombo(op).equals(textoCombo)) {
                return op;
            }
        }
        return null;
    }

    private Transportadora buscarTransportadoraPorNombre(String nombre) {
        if (nombre == null) return null;
        for (Transportadora t : listaTransportadoras) {
            if (t.getNombre().equals(nombre)) {
                return t;
            }
        }
        return null;
    }

    private String obtenerNombreTransportadora(int idTransportadora) {
        for (Transportadora t : listaTransportadoras) {
            if (t.getId() == idTransportadora) {
                return t.getNombre();
            }
        }
        return "";
    }

    private int obtenerIdUsuarioActual() {
        Usuario u = SesionActual.getInstancia().getUsuarioLogueado();
        return (u != null && u.getId() > 0) ? u.getId() : 1;
    }

    // --- EVENTOS DE VENTANA Y SESIÓN ---
    @FXML
    private void minimizarVentana() {
        Stage stage = (Stage) barraTitulo.getScene().getWindow();
        stage.setIconified(true);
    }

    @FXML
    private void cerrarAplicacion() {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Confirmar salida");
        alert.setHeaderText(null);
        alert.setContentText("¿Desea cerrar la aplicación ARES?");

        DialogPane dialogPane = alert.getDialogPane();
        dialogPane.setStyle("-fx-background-color: #181818;");
        dialogPane.lookup(".content.label").setStyle("-fx-text-fill: white;");

        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            cerrarExecutor();
            ConexionPostgresDatabase.closePool();
            Platform.exit();
            System.exit(0);
        }
    }

    @FXML
    private void cerrarSesion() {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Cerrar Sesión");
        alert.setHeaderText(null);
        alert.setContentText("¿Desea cerrar sesión y volver al inicio?");

        DialogPane dialogPane = alert.getDialogPane();
        dialogPane.setStyle("-fx-background-color: #181818;");
        dialogPane.lookup(".content.label").setStyle("-fx-text-fill: white;");

        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            SesionActual.getInstancia().cerrarSesion();
            try {
                Parent root = FXMLLoader.load(getClass().getResource("/vistas/login.fxml"));
                Stage stage = (Stage) barraTitulo.getScene().getWindow();
                stage.getScene().setRoot(root);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    private void mostrarMensaje(String titulo, String texto) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(titulo);
        alert.setHeaderText(null);
        alert.setContentText(texto);
        DialogPane dialogPane = alert.getDialogPane();
        dialogPane.setStyle("-fx-background-color: #181818;");
        dialogPane.lookup(".content.label").setStyle("-fx-text-fill: white;");
        alert.showAndWait();
    }
}
