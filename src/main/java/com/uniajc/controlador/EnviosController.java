package com.uniajc.controlador;

import com.uniajc.dao.OperacionDAO;
import com.uniajc.dao.TarifaDAO;
import com.uniajc.modelo.Operacion;
import com.uniajc.modelo.Paquete;
import com.uniajc.modelo.Tarifa;
import com.uniajc.modelo.Transportadora;
import com.uniajc.servicios.CalculadoraTarifaService;
import com.uniajc.servicios.CalculadoraTarifaService.ResultadoCalculoTarifa;
import com.uniajc.servicios.GuiaService;
import com.uniajc.servicios.PaqueteService;
import com.uniajc.servicios.ParserPeso;
import javafx.animation.PauseTransition;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.util.Duration;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class EnviosController {

    @FXML private ComboBox<String> cmbEnvioTransportadora;
    @FXML private Label lblPrefijoEnvio;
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
    @FXML private CheckBox chkMantenerPersonaEnvio;
    @FXML private Label lblNotaPaqueteEnvio;
    @FXML private Label lblErrorPesoEnvio;
    @FXML private Label lblResumenTarifaEnvio;
    @FXML private Button btnGuardarEnvio;
    @FXML private Button btnEditarEnvio;
    @FXML private Button btnEntregarEnvio;
    @FXML private Button btnCancelarEnvio;

    @FXML private TextField txtBuscarEnvio;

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
    private List<Operacion> enviosBase = Collections.emptyList();

    private PrincipalController principal;
    private PauseTransition debounceCalculo;
    private ResultadoCalculoTarifa ultimoCalculoValido = null;
    private Operacion envioEditando = null;
    private String numeroGuiaOriginalEdicion = null;
    private boolean ignorarEventosPeso = false;

    public void configurar(PrincipalController principal) {
        this.principal = principal;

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

        txtBuscarEnvio.textProperty().addListener((obs, o, n) -> aplicarFiltroEnviosEnMemoria());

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
        actualizarEtiquetaPrefijo(principal.buscarTransportadoraPorNombre(cmbEnvioTransportadora.getValue()));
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
        List<Operacion> envios = new ArrayList<>();
        if (todas != null) {
            for (Operacion op : todas) {
                if (op.esEnvio()) {
                    envios.add(op);
                }
            }
        }
        enviosBase = List.copyOf(envios);
        aplicarFiltroEnviosEnMemoria();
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
            actualizarEtiquetaPrefijo(t);
            if (t != null) {
                asegurarTarifasAsync(t.getId(), () -> recalcularTarifaAutomatica(false));
            } else {
                recalcularTarifaAutomatica(false);
            }
            actualizarEstadoBotonGuardar();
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
        txtEnvioPaqueteNombre.textProperty().addListener((obs, o, n) -> actualizarEstadoBotonGuardar());
        txtEnvioPaqueteCantidad.textProperty().addListener((obs, o, n) -> actualizarEstadoBotonGuardar());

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

    private void actualizarEtiquetaPrefijo(Transportadora t) {
        if (lblPrefijoEnvio != null) {
            lblPrefijoEnvio.setText(t != null ? t.obtenerPrefijoEfectivo() + "-" : "-");
        }
    }

    private String resolverGuiaEnvio(Transportadora t) {
        String entrada = txtEnvioGuia.getText() != null ? txtEnvioGuia.getText().trim() : "";
        if (envioEditando != null
                && envioEditando.getIdTransportadora() == t.getId()
                && numeroGuiaOriginalEdicion != null
                && numeroGuiaOriginalEdicion.equalsIgnoreCase(entrada)) {
            return envioEditando.getGuia();
        }
        return GuiaService.construirYValidar(t.obtenerPrefijoEfectivo(), entrada);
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
        String entradaGuia = txtEnvioGuia.getText() != null ? txtEnvioGuia.getText().trim() : "";
        String remitente = txtEnvioRemitente.getText() != null ? txtEnvioRemitente.getText().trim() : "";
        String destinatario = txtEnvioDestinatario.getText() != null ? txtEnvioDestinatario.getText().trim() : "";

        String guiaResuelta = null;
        String errorGuia = null;
        if (t != null && !entradaGuia.isEmpty()) {
            try {
                guiaResuelta = resolverGuiaEnvio(t);
                if (!esGuiaUnica(t.getId(), guiaResuelta)) {
                    errorGuia = "Esa guía ya está registrada para esta transportadora";
                }
            } catch (IllegalArgumentException ex) {
                errorGuia = ex.getMessage();
            }
        }

        if (errorGuia != null) {
            mostrarError(errorGuia);
        } else if (lblErrorPesoEnvio.isVisible() && esMensajeDeGuia(lblErrorPesoEnvio.getText())) {
            ocultarError();
        }

        String nomPaq = txtEnvioPaqueteNombre.getText() != null ? txtEnvioPaqueteNombre.getText().trim() : "";
        boolean productoValido = (envioEditando != null) || !nomPaq.isEmpty();

        boolean valido = t != null
                && guiaResuelta != null
                && errorGuia == null
                && !remitente.isEmpty()
                && !destinatario.isEmpty()
                && productoValido
                && ultimoCalculoValido != null;
        btnGuardarEnvio.setDisable(!valido);
    }

    private boolean esMensajeDeGuia(String msg) {
        if (msg == null) {
            return false;
        }
        return msg.contains("guía") || msg.contains("prefijo");
    }

    @FXML
    private void guardarEnvio() {
        Transportadora t = principal.buscarTransportadoraPorNombre(cmbEnvioTransportadora.getValue());
        if (t == null) {
            mostrarError("Seleccione una transportadora.");
            return;
        }
        if (!t.soportaEnvios()) {
            mostrarError("La transportadora seleccionada no está habilitada para envíos.");
            return;
        }

        String guia;
        try {
            guia = resolverGuiaEnvio(t);
        } catch (IllegalArgumentException ex) {
            mostrarError(ex.getMessage());
            return;
        }
        if (!esGuiaUnica(t.getId(), guia)) {
            mostrarError("Esa guía ya está registrada para esta transportadora");
            return;
        }

        String remitente = txtEnvioRemitente.getText() != null ? txtEnvioRemitente.getText().trim() : "";
        String destinatario = txtEnvioDestinatario.getText() != null ? txtEnvioDestinatario.getText().trim() : "";
        String obs = txtEnvioObservaciones.getText() != null ? txtEnvioObservaciones.getText().trim() : "";

        if (remitente.isEmpty() || destinatario.isEmpty()) {
            mostrarError("Remitente y destinatario son obligatorios.");
            return;
        }
        if (remitente.length() > PaqueteService.MAX_NOMBRE_PERSONA
                || destinatario.length() > PaqueteService.MAX_NOMBRE_PERSONA) {
            mostrarError("Remitente y destinatario no pueden superar los 100 caracteres.");
            return;
        }

        String telefono;
        try {
            telefono = PaqueteService.validarTelefonoOpcional(txtEnvioTelefonoDest.getText());
        } catch (IllegalArgumentException ex) {
            mostrarError(ex.getMessage());
            return;
        }

        Paquete paqueteInicial = null;
        if (envioEditando == null) {
            String nomPaq;
            int cant;
            try {
                nomPaq = PaqueteService.normalizarNombreProducto(txtEnvioPaqueteNombre.getText(), Operacion.ENVIO);
                cant = PaqueteService.validarCantidad(txtEnvioPaqueteCantidad.getText());
            } catch (IllegalArgumentException ex) {
                mostrarError(ex.getMessage());
                return;
            }
            String descPaq = txtEnvioPaqueteDescripcion.getText() != null ? txtEnvioPaqueteDescripcion.getText().trim() : "";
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
                asegurarTarifasAsync(t.getId(), () -> recalcularTarifaAutomatica(false));
                mostrarError("Cargando tarifas de " + t.getNombre() + ". Intenta guardar en un momento.");
                return;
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
        boolean mantenerPersona = (editando == null) && chkMantenerPersonaEnvio != null && chkMantenerPersonaEnvio.isSelected();

        btnGuardarEnvio.setDisable(true);
        principal.ejecutarEscrituraAsync(() -> {
            if (editando == null) {
                Operacion op = new Operacion();
                op.setIdTransportadora(t.getId());
                op.setIdUsuario(idUsuario);
                op.setTipo(Operacion.ENVIO);
                op.setGuia(guia);
                op.setRemitente(remitente);
                op.setDestinatario(destinatario);
                op.setTelefonoDestinatario(telefono);
                op.setPeso(pesoNormalizado);
                op.setCosto(costoCalculado);
                op.setObservaciones(obs.isEmpty() ? null : obs);
                operacionDAO.insertarConPaquetes(op, Collections.singletonList(paqFinal));
            } else {
                editando.setIdTransportadora(t.getId());
                editando.setGuia(guia);
                editando.setRemitente(remitente);
                editando.setDestinatario(destinatario);
                editando.setTelefonoDestinatario(telefono);
                editando.setPeso(pesoNormalizado);
                editando.setCosto(costoCalculado);
                editando.setObservaciones(obs.isEmpty() ? null : obs);
                operacionDAO.actualizar(editando);
            }
        }, () -> {
            if (mantenerPersona) {
                limpiarSoloPaqueteYGuia();
            } else {
                limpiarCamposEnvio();
            }
            principal.refrescarOperacionesYPaquetesAsync();
        }, this::actualizarEstadoBotonGuardar, "Error al guardar envío");
    }

    private void limpiarSoloPaqueteYGuia() {
        envioEditando = null;
        numeroGuiaOriginalEdicion = null;
        txtEnvioGuia.clear();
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
        habilitarCamposProducto(true);
        ocultarError();
        reiniciarVistaCalculo();
        txtEnvioGuia.requestFocus();
    }

    private void habilitarCamposProducto(boolean habilitar) {
        txtEnvioPaqueteNombre.setDisable(!habilitar);
        txtEnvioPaqueteCantidad.setDisable(!habilitar);
        txtEnvioPaqueteDescripcion.setDisable(!habilitar);
        UIHelper.mostrarVisible(lblNotaPaqueteEnvio, !habilitar);
    }

    @FXML
    private void cargarEnvioSeleccionado() {
        Operacion op = tblEnvios.getSelectionModel().getSelectedItem();
        if (op == null) {
            UIHelper.mostrarMensaje("Selección requerida", "Seleccione un envío de la tabla.");
            return;
        }
        envioEditando = op;
        String nombreTrans = principal.obtenerNombreTransportadora(op.getIdTransportadora());
        cmbEnvioTransportadora.setValue(nombreTrans);
        Transportadora t = principal.buscarTransportadoraPorNombre(nombreTrans);
        actualizarEtiquetaPrefijo(t);
        String prefijo = t != null ? t.obtenerPrefijoEfectivo() : "";
        String numSeparado = GuiaService.separarNumero(op.getGuia(), prefijo);
        numeroGuiaOriginalEdicion = numSeparado;
        txtEnvioGuia.setText(numSeparado);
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
        txtEnvioPaqueteCantidad.setText("1");
        txtEnvioPaqueteDescripcion.clear();
        habilitarCamposProducto(false);
        recalcularTarifaAutomatica(false);
    }

    @FXML
    private void limpiarCamposEnvio() {
        envioEditando = null;
        numeroGuiaOriginalEdicion = null;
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
        habilitarCamposProducto(true);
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

        btnEntregarEnvio.setDisable(true);
        principal.ejecutarEscrituraAsync(
                () -> {
                    if (!operacionDAO.registrarEntregaConObservacion(
                            idOp, entrega.nombreReceptor(), entrega.documentoReceptor(),
                            idUsuario, entrega.notaVerificacion())) {
                        throw new IllegalStateException("No se pudo registrar la entrega.");
                    }
                },
                principal::cargarOperacionesAsync,
                () -> btnEntregarEnvio.setDisable(false),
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
        btnCancelarEnvio.setDisable(true);
        principal.ejecutarEscrituraAsync(
                () -> {
                    if (!operacionDAO.cancelar(idOp)) {
                        throw new IllegalStateException("No se pudo cancelar el envío.");
                    }
                },
                principal::cargarOperacionesAsync,
                () -> btnCancelarEnvio.setDisable(false),
                "Error al cancelar envío"
        );
    }

    private void aplicarFiltroEnviosEnMemoria() {
        Operacion seleccionada = tblEnvios.getSelectionModel().getSelectedItem();
        Integer idSeleccionado = seleccionada != null ? seleccionada.getId() : null;

        String texto = normalizarTexto(txtBuscarEnvio.getText());
        List<Operacion> filtrados = new ArrayList<>();
        for (Operacion op : enviosBase) {
            if (texto.isEmpty() || coincideBusqueda(op, texto)) {
                filtrados.add(op);
            }
        }
        listaEnvios.setAll(filtrados);
        if (idSeleccionado != null) {
            for (Operacion op : listaEnvios) {
                if (op.getId() == idSeleccionado) {
                    tblEnvios.getSelectionModel().select(op);
                    break;
                }
            }
        }
    }

    private boolean coincideBusqueda(Operacion op, String textoNormalizado) {
        return GuiaService.coincideGuia(op.getGuia(), txtBuscarEnvio.getText())
                || normalizarTexto(op.getRemitente()).contains(textoNormalizado)
                || normalizarTexto(op.getDestinatario()).contains(textoNormalizado);
    }

    private static String normalizarTexto(String texto) {
        if (texto == null || texto.isBlank()) {
            return "";
        }
        String sinTildes = Normalizer.normalize(texto.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return sinTildes.toLowerCase(Locale.ROOT);
    }

    @FXML
    private void limpiarFiltroEnvios() {
        txtBuscarEnvio.clear();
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
