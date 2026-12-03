package com.uniajc.controlador;

import com.uniajc.dao.OperacionDAO;
import com.uniajc.dao.TarifaDAO;
import com.uniajc.modelo.Operacion;
import com.uniajc.modelo.Paquete;
import com.uniajc.modelo.Tarifa;
import com.uniajc.modelo.Transportadora;
import com.uniajc.servicios.CalculadoraTarifaService;
import com.uniajc.servicios.CalculadoraTarifaService.ResultadoCalculoTarifa;
import com.uniajc.servicios.ParserPeso;
import javafx.animation.PauseTransition;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.util.Duration;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class EnviosController {

    @FXML private ComboBox<String> cmbEnvioTransportadora;
    @FXML private TextField txtEnvioGuia;
    @FXML private TextField txtEnvioRemitente;
    @FXML private TextField txtEnvioDestinatario;
    @FXML private TextField txtEnvioTelefonoDest;
    @FXML private TextField txtEnvioPeso;
    @FXML private TextField txtEnvioCosto;
    @FXML private TextField txtEnvioObservaciones;
    @FXML private TextField txtEnvioLargo;
    @FXML private TextField txtEnvioAncho;
    @FXML private TextField txtEnvioAlto;
    @FXML private TextField txtEnvioPaqueteNombre;
    @FXML private TextField txtEnvioPaqueteCantidad;
    @FXML private TextField txtEnvioPaqueteDescripcion;
    @FXML private Label lblErrorPesoEnvio;
    @FXML private Label lblResumenTarifaEnvio;
    @FXML private Button btnCalcularTarifaEnvio;
    @FXML private Button btnGuardarEnvio;
    @FXML private Button btnExcelEnvios;
    @FXML private Button btnEditarEnvio;

    @FXML private TextField txtBuscarEnvio;
    @FXML private DatePicker dpEnvioDesde;
    @FXML private DatePicker dpEnvioHasta;

    @FXML private TableView<Operacion> tblEnvios;
    @FXML private TableColumn<Operacion, String> colEnvFecha;
    @FXML private TableColumn<Operacion, String> colEnvGuia;
    @FXML private TableColumn<Operacion, String> colEnvTransportadora;
    @FXML private TableColumn<Operacion, String> colEnvRemitente;
    @FXML private TableColumn<Operacion, String> colEnvDestinatario;
    @FXML private TableColumn<Operacion, BigDecimal> colEnvPeso;
    @FXML private TableColumn<Operacion, BigDecimal> colEnvCosto;
    @FXML private TableColumn<Operacion, String> colEnvEstado;

    private final OperacionDAO operacionDAO = new OperacionDAO();
    private final TarifaDAO tarifaDAO = new TarifaDAO();
    private final CalculadoraTarifaService calculadoraTarifaService = new CalculadoraTarifaService();

    private final ObservableList<Operacion> listaEnvios = FXCollections.observableArrayList();
    private final Map<Integer, List<Tarifa>> cacheTarifas = new ConcurrentHashMap<>();

    private PrincipalController principal;
    private PauseTransition debounceCalculo;
    private ResultadoCalculoTarifa ultimoCalculoValido = null;
    private Operacion envioEditando = null;
    private boolean ignorarEventosPeso = false;

    public void configurar(PrincipalController principal) {
        this.principal = principal;

        boolean esAdmin = UIHelper.esAdministradorActual();
        UIHelper.mostrarVisible(btnExcelEnvios, esAdmin);
        UIHelper.mostrarVisible(btnEditarEnvio, esAdmin);
        UIHelper.configurarTabla(tblEnvios);

        colEnvFecha.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getFecha() != null ? d.getValue().getFecha().format(UIHelper.FORMATO_FECHA) : ""));
        colEnvGuia.setCellValueFactory(new PropertyValueFactory<>("guia"));
        colEnvTransportadora.setCellValueFactory(d -> new SimpleStringProperty(
                principal.obtenerNombreTransportadora(d.getValue().getIdTransportadora())));
        colEnvRemitente.setCellValueFactory(new PropertyValueFactory<>("remitente"));
        colEnvDestinatario.setCellValueFactory(new PropertyValueFactory<>("destinatario"));
        colEnvPeso.setCellValueFactory(new PropertyValueFactory<>("peso"));
        colEnvCosto.setCellValueFactory(new PropertyValueFactory<>("costo"));
        colEnvEstado.setCellValueFactory(new PropertyValueFactory<>("estado"));

        UIHelper.configurarColumnaDinero(colEnvCosto);
        UIHelper.configurarColumnaEstadoOperacion(colEnvEstado);
        tblEnvios.setItems(listaEnvios);

        configurarFormulario();
    }

    public void actualizarTransportadoras(List<Transportadora> transportadoras) {
        String seleccionada = cmbEnvioTransportadora.getValue();
        cmbEnvioTransportadora.getItems().clear();
        for (Transportadora t : transportadoras) {
            if (t.soportaEnvios()) {
                cmbEnvioTransportadora.getItems().add(t.getNombre());
            }
        }
        if (seleccionada != null && cmbEnvioTransportadora.getItems().contains(seleccionada)) {
            cmbEnvioTransportadora.setValue(seleccionada);
        } else if (!cmbEnvioTransportadora.getItems().isEmpty()) {
            cmbEnvioTransportadora.setValue(cmbEnvioTransportadora.getItems().get(0));
        }
        tblEnvios.refresh();
        recalcularTarifaAutomatica(false);
    }

    public void actualizarTarifas(List<Tarifa> todas) {
        cacheTarifas.clear();
        if (todas != null) {
            for (Tarifa tar : todas) {
                cacheTarifas.computeIfAbsent(tar.getIdTransportadora(), k -> new ArrayList<>()).add(tar);
            }
        }
        recalcularTarifaAutomatica(false);
    }

    public void actualizarOperaciones(List<Operacion> todas) {
        if (!hayFiltrosActivos()) {
            List<Operacion> envios = new ArrayList<>();
            for (Operacion op : todas) {
                if (op.esEnvio()) {
                    envios.add(op);
                }
            }
            listaEnvios.setAll(envios);
        } else {
            filtrarEnvios();
        }
        actualizarEstadoBotonGuardar();
    }

    public void invalidarCacheTarifas() {
        cacheTarifas.clear();
        recalcularTarifaAutomatica(false);
    }

    private void configurarFormulario() {
        debounceCalculo = new PauseTransition(Duration.millis(300));
        debounceCalculo.setOnFinished(e -> recalcularTarifaAutomatica(false));

        txtEnvioPeso.setTextFormatter(new TextFormatter<>(ParserPeso.crearFiltroPeso(this::mostrarError)));
        txtEnvioPeso.focusedProperty().addListener((obs, oldF, newF) -> {
            if (!newF) {
                normalizarCampoPeso();
            }
        });

        cmbEnvioTransportadora.valueProperty().addListener((obs, oldVal, newVal) -> {
            Transportadora t = principal.buscarTransportadoraPorNombre(newVal);
            if (t != null) {
                asegurarTarifasAsync(t.getId(), () -> recalcularTarifaAutomatica(false));
            } else {
                recalcularTarifaAutomatica(false);
            }
        });

        txtEnvioPeso.textProperty().addListener((obs, o, n) -> {
            if (!ignorarEventosPeso) {
                programarRecalculo();
            }
        });
        txtEnvioLargo.textProperty().addListener((obs, o, n) -> programarRecalculo());
        txtEnvioAncho.textProperty().addListener((obs, o, n) -> programarRecalculo());
        txtEnvioAlto.textProperty().addListener((obs, o, n) -> programarRecalculo());

        txtEnvioGuia.textProperty().addListener((obs, o, n) -> actualizarEstadoBotonGuardar());
        txtEnvioRemitente.textProperty().addListener((obs, o, n) -> actualizarEstadoBotonGuardar());
        txtEnvioDestinatario.textProperty().addListener((obs, o, n) -> actualizarEstadoBotonGuardar());

        reiniciarVistaCalculo();
    }

    private void programarRecalculo() {
        ultimoCalculoValido = null;
        actualizarEstadoBotonGuardar();
        debounceCalculo.playFromStart();
    }

    private void normalizarCampoPeso() {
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
            ocultarError();
            recalcularTarifaAutomatica(false);
        } catch (IllegalArgumentException ex) {
            mostrarError(ex.getMessage());
            reiniciarVistaCalculo();
        }
    }

    private void asegurarTarifasAsync(int idTransportadora, Runnable callback) {
        if (cacheTarifas.containsKey(idTransportadora)) {
            if (callback != null) {
                callback.run();
            }
            return;
        }

        txtEnvioCosto.setText("Calculando...");
        principal.iniciarIndicadorCarga();
        Task<List<Tarifa>> task = new Task<>() {
            @Override
            protected List<Tarifa> call() {
                return tarifaDAO.listarPorTransportadora(idTransportadora);
            }
        };
        task.setOnSucceeded(e -> {
            principal.finalizarIndicadorCarga(null);
            cacheTarifas.put(idTransportadora, task.getValue());
            if (callback != null) {
                callback.run();
            }
        });
        task.setOnFailed(e -> {
            principal.finalizarIndicadorCarga(null);
            reiniciarVistaCalculo();
        });
        UIHelper.executor().submit(task);
    }

    @FXML
    private void calcularTarifaEnvio() {
        if (debounceCalculo != null) {
            debounceCalculo.stop();
        }
        normalizarCampoPeso();
        recalcularTarifaAutomatica(true);
    }

    private void recalcularTarifaAutomatica(boolean forzado) {
        ultimoCalculoValido = null;
        String textoPeso = txtEnvioPeso.getText();
        if (textoPeso == null || textoPeso.isBlank()) {
            if (forzado) {
                mostrarError(ParserPeso.MSG_VACIO);
            } else {
                ocultarError();
            }
            reiniciarVistaCalculo();
            return;
        }

        BigDecimal pesoReal;
        try {
            pesoReal = ParserPeso.parsearKg(textoPeso);
            ocultarError();
        } catch (IllegalArgumentException ex) {
            mostrarError(ex.getMessage());
            reiniciarVistaCalculo();
            return;
        }

        BigDecimal[] dimensiones;
        try {
            dimensiones = leerDimensionesOpcionales();
        } catch (IllegalArgumentException ex) {
            mostrarError(ex.getMessage());
            reiniciarVistaCalculo();
            return;
        }

        Transportadora t = principal.buscarTransportadoraPorNombre(cmbEnvioTransportadora.getValue());
        if (t == null) {
            if (forzado) {
                mostrarError("Seleccione una transportadora para calcular la tarifa.");
            } else {
                lblResumenTarifaEnvio.setText("Seleccione una transportadora para calcular la tarifa.");
            }
            reiniciarVistaCalculoSinTextoResumen();
            return;
        }

        List<Tarifa> tarifas = cacheTarifas.get(t.getId());
        if (tarifas == null) {
            asegurarTarifasAsync(t.getId(), () -> recalcularTarifaAutomatica(forzado));
            return;
        }

        try {
            ResultadoCalculoTarifa res = calculadoraTarifaService.calcular(
                    pesoReal, dimensiones[0], dimensiones[1], dimensiones[2], tarifas);
            ultimoCalculoValido = res;
            ocultarError();
            txtEnvioCosto.setText(CalculadoraTarifaService.formatearDinero(res.getCostoTotal()));
            lblResumenTarifaEnvio.setText(CalculadoraTarifaService.formatearResumenDesglose(res));
        } catch (IllegalArgumentException ex) {
            mostrarError(ex.getMessage());
            reiniciarVistaCalculo();
        }
        actualizarEstadoBotonGuardar();
    }

    private BigDecimal[] leerDimensionesOpcionales() {
        String sLargo = txtEnvioLargo.getText() != null ? txtEnvioLargo.getText().trim() : "";
        String sAncho = txtEnvioAncho.getText() != null ? txtEnvioAncho.getText().trim() : "";
        String sAlto = txtEnvioAlto.getText() != null ? txtEnvioAlto.getText().trim() : "";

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

    private boolean esGuiaUnica(int idTransportadora, String guia) {
        if (guia == null || guia.isBlank()) {
            return false;
        }
        for (Operacion op : principal.getOperacionesCache()) {
            if (envioEditando != null && op.getId() == envioEditando.getId()) {
                continue;
            }
            if (op.getIdTransportadora() == idTransportadora
                    && op.esEnvio()
                    && guia.equalsIgnoreCase(op.getGuia())) {
                return false;
            }
        }
        return true;
    }

    private void actualizarEstadoBotonGuardar() {
        Transportadora t = principal.buscarTransportadoraPorNombre(cmbEnvioTransportadora.getValue());
        String guia = txtEnvioGuia.getText() != null ? txtEnvioGuia.getText().trim() : "";
        String remitente = txtEnvioRemitente.getText() != null ? txtEnvioRemitente.getText().trim() : "";
        String destinatario = txtEnvioDestinatario.getText() != null ? txtEnvioDestinatario.getText().trim() : "";

        boolean guiaDuplicada = t != null && !guia.isEmpty() && !esGuiaUnica(t.getId(), guia);
        if (guiaDuplicada) {
            mostrarError("La guía " + guia + " ya está registrada para " + t.getNombre() + ".");
        } else if (lblErrorPesoEnvio.isVisible() && lblErrorPesoEnvio.getText().startsWith("La guía ")) {
            ocultarError();
        }

        boolean valido = t != null
                && !guia.isEmpty()
                && !guiaDuplicada
                && !remitente.isEmpty()
                && !destinatario.isEmpty()
                && ultimoCalculoValido != null;
        btnGuardarEnvio.setDisable(!valido);
    }

    @FXML
    private void guardarEnvio() {
        Transportadora t = principal.buscarTransportadoraPorNombre(cmbEnvioTransportadora.getValue());
        if (t == null) {
            mostrarError("Seleccione una transportadora.");
            return;
        }
        if (envioEditando != null && !UIHelper.esAdministradorActual()) {
            mostrarError("Solo el Administrador puede editar envíos ya registrados.");
            return;
        }

        String guia = txtEnvioGuia.getText().trim();
        String remitente = txtEnvioRemitente.getText().trim();
        String destinatario = txtEnvioDestinatario.getText().trim();
        String telefono = txtEnvioTelefonoDest.getText() != null ? txtEnvioTelefonoDest.getText().trim() : "";
        String obs = txtEnvioObservaciones.getText() != null ? txtEnvioObservaciones.getText().trim() : "";

        if (guia.isEmpty() || !esGuiaUnica(t.getId(), guia)) {
            mostrarError("El número de guía es obligatorio y no debe repetirse para esta transportadora.");
            return;
        }
        if (remitente.isEmpty() || destinatario.isEmpty()) {
            mostrarError("Remitente y destinatario son obligatorios.");
            return;
        }
        if (!telefono.isEmpty() && !telefono.matches("[0-9+\\-\\s]{7,20}")) {
            mostrarError("Teléfono de destinatario inválido (use 7 a 20 dígitos).");
            return;
        }

        String nomPaq = txtEnvioPaqueteNombre.getText() != null ? txtEnvioPaqueteNombre.getText().trim() : "";
        String descPaq = txtEnvioPaqueteDescripcion.getText() != null ? txtEnvioPaqueteDescripcion.getText().trim() : "";
        Paquete paqueteInicial = null;
        if (envioEditando == null && !nomPaq.isEmpty()) {
            int cant;
            try {
                cant = Integer.parseInt(txtEnvioPaqueteCantidad.getText().trim());
                if (cant <= 0) {
                    throw new NumberFormatException();
                }
            } catch (NumberFormatException ex) {
                mostrarError("La cantidad del paquete inicial debe ser un entero mayor que 0.");
                return;
            }
            paqueteInicial = new Paquete();
            paqueteInicial.setNombreProducto(nomPaq);
            paqueteInicial.setCantidad(cant);
            paqueteInicial.setDescripcion(descPaq.isEmpty() ? null : descPaq);
        }

        BigDecimal pesoReal;
        BigDecimal[] dimensiones;
        ResultadoCalculoTarifa resultadoFinal;
        try {
            pesoReal = ParserPeso.parsearKg(txtEnvioPeso.getText());
            dimensiones = leerDimensionesOpcionales();
            List<Tarifa> tarifas = cacheTarifas.get(t.getId());
            if (tarifas == null) {
                tarifas = tarifaDAO.listarPorTransportadora(t.getId());
                cacheTarifas.put(t.getId(), tarifas);
            }
            resultadoFinal = calculadoraTarifaService.calcular(
                    pesoReal, dimensiones[0], dimensiones[1], dimensiones[2], tarifas);
        } catch (IllegalArgumentException ex) {
            mostrarError(ex.getMessage());
            return;
        }

        BigDecimal pesoNormalizado = resultadoFinal.getPesoRealKg();
        BigDecimal costoCalculado = resultadoFinal.getCostoTotal();
        int idUsuario = UIHelper.obtenerIdUsuarioActual();
        Operacion editando = envioEditando;
        Paquete paqFinal = paqueteInicial;

        principal.ejecutarEscrituraAsync(() -> {
            if (editando == null) {
                Operacion op = new Operacion();
                op.setIdTransportadora(t.getId());
                op.setIdUsuario(idUsuario);
                op.setTipo(Operacion.ENVIO);
                op.setGuia(guia);
                op.setRemitente(remitente);
                op.setDestinatario(destinatario);
                op.setTelefonoDestinatario(telefono.isEmpty() ? null : telefono);
                op.setPeso(pesoNormalizado);
                op.setCosto(costoCalculado);
                op.setObservaciones(obs.isEmpty() ? null : obs);
                if (paqFinal != null) {
                    operacionDAO.insertarConPaquetes(op, Collections.singletonList(paqFinal));
                } else {
                    operacionDAO.insertar(op);
                }
            } else {
                editando.setIdTransportadora(t.getId());
                editando.setGuia(guia);
                editando.setRemitente(remitente);
                editando.setDestinatario(destinatario);
                editando.setTelefonoDestinatario(telefono.isEmpty() ? null : telefono);
                editando.setPeso(pesoNormalizado);
                editando.setCosto(costoCalculado);
                editando.setObservaciones(obs.isEmpty() ? null : obs);
                operacionDAO.actualizar(editando);
            }
        }, () -> {
            limpiarCamposEnvio();
            principal.cargarOperacionesAsync();
            if (paqFinal != null) {
                principal.cargarPaquetesAsync();
            }
        }, "Error al guardar envío");
    }

    @FXML
    private void cargarEnvioSeleccionado() {
        if (!UIHelper.esAdministradorActual()) {
            UIHelper.mostrarError("Acceso denegado", "Solo el Administrador puede editar envíos registrados.");
            return;
        }
        Operacion op = tblEnvios.getSelectionModel().getSelectedItem();
        if (op == null) {
            UIHelper.mostrarMensaje("Selección requerida", "Seleccione un envío de la tabla.");
            return;
        }
        envioEditando = op;
        cmbEnvioTransportadora.setValue(principal.obtenerNombreTransportadora(op.getIdTransportadora()));
        txtEnvioGuia.setText(op.getGuia());
        txtEnvioRemitente.setText(op.getRemitente());
        txtEnvioDestinatario.setText(op.getDestinatario());
        txtEnvioTelefonoDest.setText(op.getTelefonoDestinatario() != null ? op.getTelefonoDestinatario() : "");
        ignorarEventosPeso = true;
        txtEnvioPeso.setText(op.getPeso() != null ? ParserPeso.formatearKg(op.getPeso()) : "");
        ignorarEventosPeso = false;
        txtEnvioObservaciones.setText(op.getObservaciones() != null ? op.getObservaciones() : "");
        txtEnvioLargo.clear();
        txtEnvioAncho.clear();
        txtEnvioAlto.clear();
        txtEnvioPaqueteNombre.clear();
        txtEnvioPaqueteDescripcion.clear();
        recalcularTarifaAutomatica(false);
    }

    @FXML
    private void limpiarCamposEnvio() {
        envioEditando = null;
        txtEnvioGuia.clear();
        txtEnvioRemitente.clear();
        txtEnvioDestinatario.clear();
        txtEnvioTelefonoDest.clear();
        ignorarEventosPeso = true;
        txtEnvioPeso.clear();
        ignorarEventosPeso = false;
        txtEnvioObservaciones.clear();
        txtEnvioLargo.clear();
        txtEnvioAncho.clear();
        txtEnvioAlto.clear();
        txtEnvioPaqueteNombre.clear();
        txtEnvioPaqueteCantidad.setText("1");
        txtEnvioPaqueteDescripcion.clear();
        ocultarError();
        reiniciarVistaCalculo();
    }

    @FXML
    private void entregarEnvioSeleccionado() {
        Operacion op = tblEnvios.getSelectionModel().getSelectedItem();
        if (op == null) {
            UIHelper.mostrarMensaje("Selección requerida", "Seleccione un envío de la tabla.");
            return;
        }
        if (!op.puedeCambiarEstado()) {
            UIHelper.mostrarError("Envío cerrado", "Solo se pueden entregar envíos en estado REGISTRADO.");
            return;
        }
        Optional<UIHelper.DatosEntrega> datos = UIHelper.solicitarDatosEntrega(op);
        if (datos.isEmpty()) {
            return;
        }
        UIHelper.DatosEntrega entrega = datos.get();
        int idOp = op.getId();
        int idUsuario = UIHelper.obtenerIdUsuarioActual();

        principal.ejecutarEscrituraAsync(
                () -> {
                    if (!operacionDAO.registrarEntrega(idOp, entrega.nombreReceptor(), entrega.documentoReceptor(), idUsuario)) {
                        throw new IllegalStateException("No se pudo registrar la entrega.");
                    }
                },
                principal::cargarOperacionesAsync,
                "Error al confirmar entrega"
        );
    }

    @FXML
    private void cancelarEnvioSeleccionado() {
        Operacion op = tblEnvios.getSelectionModel().getSelectedItem();
        if (op == null) {
            UIHelper.mostrarMensaje("Selección requerida", "Seleccione un envío de la tabla.");
            return;
        }
        if (!op.puedeCambiarEstado()) {
            UIHelper.mostrarError("Envío cerrado", "Solo se pueden cancelar envíos en estado REGISTRADO.");
            return;
        }
        if (!UIHelper.confirmar("Cancelar Envío", "¿Confirma cancelar el envío " + op.getGuia() + "?")) {
            return;
        }
        int idOp = op.getId();
        principal.ejecutarEscrituraAsync(
                () -> {
                    if (!operacionDAO.cancelar(idOp)) {
                        throw new IllegalStateException("No se pudo cancelar el envío.");
                    }
                },
                principal::cargarOperacionesAsync,
                "Error al cancelar envío"
        );
    }

    @FXML
    private void abrirReporteExcel() {
        UIHelper.mostrarDialogoExportacionExcel(principal::actualizarMensajeBarra);
    }

    private boolean hayFiltrosActivos() {
        String txt = txtBuscarEnvio.getText() != null ? txtBuscarEnvio.getText().trim() : "";
        return !txt.isEmpty() || dpEnvioDesde.getValue() != null || dpEnvioHasta.getValue() != null;
    }

    @FXML
    private void filtrarEnvios() {
        String guia = txtBuscarEnvio.getText();
        LocalDate desde = dpEnvioDesde.getValue();
        LocalDate hasta = dpEnvioHasta.getValue();
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            UIHelper.mostrarError("Rango inválido", "La fecha inicial no puede ser posterior a la fecha final.");
            return;
        }
        principal.iniciarIndicadorCarga();
        Task<List<Operacion>> task = new Task<>() {
            @Override
            protected List<Operacion> call() {
                return operacionDAO.buscarPorFiltro(guia, desde, hasta, Operacion.ENVIO, null);
            }
        };
        task.setOnSucceeded(e -> {
            listaEnvios.setAll(task.getValue());
            principal.finalizarIndicadorCarga(null);
        });
        task.setOnFailed(e -> principal.finalizarIndicadorCarga(null));
        UIHelper.executor().submit(task);
    }

    @FXML
    private void limpiarFiltroEnvios() {
        txtBuscarEnvio.clear();
        dpEnvioDesde.setValue(null);
        dpEnvioHasta.setValue(null);
        actualizarOperaciones(principal.getOperacionesCache());
    }

    private void mostrarError(String mensaje) {
        lblErrorPesoEnvio.setText(mensaje);
        UIHelper.mostrarVisible(lblErrorPesoEnvio, true);
    }

    private void ocultarError() {
        lblErrorPesoEnvio.setText("");
        UIHelper.mostrarVisible(lblErrorPesoEnvio, false);
    }

    private void reiniciarVistaCalculo() {
        ultimoCalculoValido = null;
        txtEnvioCosto.setText("-");
        lblResumenTarifaEnvio.setText("Peso facturable: - | Flete: - | Seguro: - | Total: -");
        actualizarEstadoBotonGuardar();
    }

    private void reiniciarVistaCalculoSinTextoResumen() {
        ultimoCalculoValido = null;
        txtEnvioCosto.setText("-");
        actualizarEstadoBotonGuardar();
    }
}
