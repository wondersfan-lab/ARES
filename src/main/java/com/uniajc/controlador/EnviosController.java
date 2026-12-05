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

    private static final String TODAS = "TODAS";
    private static final String TODOS = "TODOS";

    @FXML private ComboBox<String> cmbEnvioTransportadora;
    @FXML private Label lblPrefijoEnvio;
    @FXML private TextField txtEnvioGuia;
    @FXML private TextField txtEnvioRemitente;
    @FXML private TextField txtEnvioDestinatario;
    @FXML private TextField txtEnvioDocumentoDest;
    @FXML private TextField txtEnvioTelefonoDest;
    @FXML private TextField txtEnvioPeso;
    @FXML private TextField txtEnvioCosto;
    @FXML private TextField txtEnvioObservaciones;
    @FXML private TextField txtEnvioLargo;
    @FXML private TextField txtEnvioAncho;
    @FXML private TextField txtEnvioAlto;
    @FXML private TextField txtEnvioPesoVolumetrico;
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

    @FXML private ComboBox<String> cmbFiltroTransEnvios;
    @FXML private ComboBox<String> cmbFiltroEstadoEnvios;
    @FXML private TextField txtBuscarEnvio;

    @FXML private TableView<Operacion> tblEnvios;
    @FXML private TableColumn<Operacion, String> colEnvFecha;
    @FXML private TableColumn<Operacion, String> colEnvGuia;
    @FXML private TableColumn<Operacion, String> colEnvTransportadora;
    @FXML private TableColumn<Operacion, String> colEnvRemitente;
    @FXML private TableColumn<Operacion, String> colEnvDestinatario;
    @FXML private TableColumn<Operacion, String> colEnvDocumento;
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
    private boolean actualizandoFiltros = false;

    public void configurar(PrincipalController principal) {
        this.principal = principal;

        UIHelper.configurarTabla(tblEnvios);

        cmbFiltroTransEnvios.getItems().setAll(TODAS);
        cmbFiltroTransEnvios.setValue(TODAS);
        cmbFiltroEstadoEnvios.getItems().setAll(TODOS, Operacion.REGISTRADO, Operacion.ENTREGADO, Operacion.CANCELADO);
        cmbFiltroEstadoEnvios.setValue(TODOS);

        colEnvFecha.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getFecha() != null ? d.getValue().getFecha().format(UIHelper.FORMATO_FECHA) : ""));
        colEnvGuia.setCellValueFactory(new PropertyValueFactory<>("guia"));
        colEnvTransportadora.setCellValueFactory(d -> new SimpleStringProperty(
                principal.obtenerNombreTransportadora(d.getValue().getIdTransportadora())));
        colEnvRemitente.setCellValueFactory(new PropertyValueFactory<>("remitente"));
        colEnvDestinatario.setCellValueFactory(new PropertyValueFactory<>("destinatario"));
        colEnvDocumento.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getDocumentoDestinatario() != null && !d.getValue().getDocumentoDestinatario().isBlank()
                        ? d.getValue().getDocumentoDestinatario() : "-"));
        colEnvPeso.setCellValueFactory(new PropertyValueFactory<>("peso"));
        colEnvCosto.setCellValueFactory(new PropertyValueFactory<>("costo"));
        colEnvEstado.setCellValueFactory(new PropertyValueFactory<>("estado"));

        UIHelper.configurarColumnaDinero(colEnvCosto);
        UIHelper.configurarColumnaEstadoOperacion(colEnvEstado);
        tblEnvios.setItems(listaEnvios);

        txtBuscarEnvio.textProperty().addListener((obs, o, n) -> {
            if (!actualizandoFiltros) {
                aplicarFiltroEnviosEnMemoria();
            }
        });
        cmbFiltroTransEnvios.valueProperty().addListener((obs, o, n) -> {
            if (!actualizandoFiltros) {
                aplicarFiltroEnviosEnMemoria();
            }
        });
        cmbFiltroEstadoEnvios.valueProperty().addListener((obs, o, n) -> {
            if (!actualizandoFiltros) {
                aplicarFiltroEnviosEnMemoria();
            }
        });

        configurarFormulario();
    }

    public void actualizarTransportadoras(List<Transportadora> transportadoras) {
        String seleccionada = cmbEnvioTransportadora.getValue();
        cmbEnvioTransportadora.getItems().clear();
        List<String> filtroItems = new ArrayList<>();
        filtroItems.add(TODAS);
        for (Transportadora t : transportadoras) {
            if (t.soportaEnvios()) {
                cmbEnvioTransportadora.getItems().add(t.getNombre());
                filtroItems.add(t.getNombre());
            }
        }
        if (seleccionada != null && cmbEnvioTransportadora.getItems().contains(seleccionada)) {
            cmbEnvioTransportadora.setValue(seleccionada);
        } else if (!cmbEnvioTransportadora.getItems().isEmpty()) {
            cmbEnvioTransportadora.setValue(cmbEnvioTransportadora.getItems().get(0));
        }

        String filtroPrevio = cmbFiltroTransEnvios.getValue();
        actualizandoFiltros = true;
        try {
            cmbFiltroTransEnvios.getItems().setAll(filtroItems);
            if (filtroPrevio != null && filtroItems.contains(filtroPrevio)) {
                cmbFiltroTransEnvios.setValue(filtroPrevio);
            } else {
                cmbFiltroTransEnvios.setValue(TODAS);
            }
        } finally {
            actualizandoFiltros = false;
        }

        actualizarEtiquetaPrefijo(principal.buscarTransportadoraPorNombre(cmbEnvioTransportadora.getValue()));
        tblEnvios.refresh();
        aplicarFiltroEnviosEnMemoria();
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
        debounceCalculo = new PauseTransition(Duration.millis(250));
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
        txtEnvioDocumentoDest.textProperty().addListener((obs, o, n) -> actualizarEstadoBotonGuardar());
        txtEnvioTelefonoDest.textProperty().addListener((obs, o, n) -> actualizarEstadoBotonGuardar());
        txtEnvioPaqueteNombre.textProperty().addListener((obs, o, n) -> actualizarEstadoBotonGuardar());
        txtEnvioPaqueteCantidad.textProperty().addListener((obs, o, n) -> actualizarEstadoBotonGuardar());
        txtEnvioPaqueteDescripcion.textProperty().addListener((obs, o, n) -> actualizarEstadoBotonGuardar());

        reiniciarVistaCalculo();
    }

    private void programarRecalculo() {
        ultimoCalculoValido = null;
        actualizarVistaPesoVolumetrico();
        actualizarEstadoBotonGuardar();
        debounceCalculo.playFromStart();
    }

    private void actualizarVistaPesoVolumetrico() {
        if (txtEnvioPesoVolumetrico == null) {
            return;
        }
        try {
            BigDecimal[] dim = leerDimensionesObligatorias();
            BigDecimal pesoVol = calculadoraTarifaService.calcularPesoVolumetrico(dim[0], dim[1], dim[2]);
            txtEnvioPesoVolumetrico.setText(ParserPeso.formatearKg(pesoVol) + " kg");
        } catch (IllegalArgumentException ex) {
            txtEnvioPesoVolumetrico.setText("-");
        }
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
        actualizarVistaPesoVolumetrico();

        String textoPeso = txtEnvioPeso.getText();
        boolean hayDimension = !textoVacio(txtEnvioLargo) || !textoVacio(txtEnvioAncho) || !textoVacio(txtEnvioAlto);
        boolean todasDimensiones = !textoVacio(txtEnvioLargo) && !textoVacio(txtEnvioAncho) && !textoVacio(txtEnvioAlto);

        BigDecimal[] dimensiones = null;
        if (todasDimensiones || hayDimension || forzado) {
            try {
                dimensiones = leerDimensionesObligatorias();
            } catch (IllegalArgumentException ex) {
                if (forzado || hayDimension) {
                    mostrarError(ex.getMessage());
                }
                reiniciarVistaCalculo();
                return;
            }
        }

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
        } catch (IllegalArgumentException ex) {
            mostrarError(ex.getMessage());
            reiniciarVistaCalculo();
            return;
        }

        if (dimensiones == null) {
            if (forzado) {
                mostrarError(CalculadoraTarifaService.MSG_DIMENSIONES_OBLIGATORIAS);
            } else {
                lblResumenTarifaEnvio.setText("Completa largo, ancho y alto en cm para calcular la tarifa.");
            }
            reiniciarVistaCalculoSinTextoResumen();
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
            txtEnvioPesoVolumetrico.setText(ParserPeso.formatearKg(res.getPesoVolumetricoKg()) + " kg");
            txtEnvioCosto.setText(CalculadoraTarifaService.formatearDinero(res.getCostoTotal()));
            lblResumenTarifaEnvio.setText(CalculadoraTarifaService.formatearResumenDesglose(res));
        } catch (IllegalArgumentException ex) {
            mostrarError(ex.getMessage());
            reiniciarVistaCalculo();
        }
        actualizarEstadoBotonGuardar();
    }

    private BigDecimal[] leerDimensionesObligatorias() {
        String sLargo = txtEnvioLargo.getText() != null ? txtEnvioLargo.getText().trim() : "";
        String sAncho = txtEnvioAncho.getText() != null ? txtEnvioAncho.getText().trim() : "";
        String sAlto = txtEnvioAlto.getText() != null ? txtEnvioAlto.getText().trim() : "";

        if (sLargo.isEmpty() || sAncho.isEmpty() || sAlto.isEmpty()) {
            throw new IllegalArgumentException(CalculadoraTarifaService.MSG_DIMENSIONES_OBLIGATORIAS);
        }
        try {
            BigDecimal largo = new BigDecimal(sLargo.replace(',', '.'));
            BigDecimal ancho = new BigDecimal(sAncho.replace(',', '.'));
            BigDecimal alto = new BigDecimal(sAlto.replace(',', '.'));
            if (largo.compareTo(BigDecimal.ZERO) <= 0
                    || ancho.compareTo(BigDecimal.ZERO) <= 0
                    || alto.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Las dimensiones deben ser mayores que 0 cm.");
            }
            if (largo.compareTo(CalculadoraTarifaService.DIMENSION_MAXIMA_CM) > 0
                    || ancho.compareTo(CalculadoraTarifaService.DIMENSION_MAXIMA_CM) > 0
                    || alto.compareTo(CalculadoraTarifaService.DIMENSION_MAXIMA_CM) > 0) {
                throw new IllegalArgumentException("Cada dimensión no puede superar los 300 cm.");
            }
            return new BigDecimal[]{largo, ancho, alto};
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Dimensiones inválidas: solo números positivos en cm.");
        }
    }

    private void actualizarEtiquetaPrefijo(Transportadora t) {
        String prefijo = t != null ? t.obtenerPrefijoEfectivo() : "";
        if (lblPrefijoEnvio != null) {
            lblPrefijoEnvio.setText(!prefijo.isEmpty() ? prefijo + "-" : "-");
        }
        if (txtEnvioGuia != null && !prefijo.isEmpty()) {
            txtEnvioGuia.setPromptText(GuiaService.promptNumeroPorPrefijo(prefijo));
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
        String docDest = txtEnvioDocumentoDest.getText() != null ? txtEnvioDocumentoDest.getText().trim() : "";
        String telDest = txtEnvioTelefonoDest.getText() != null ? txtEnvioTelefonoDest.getText().trim() : "";

        String guiaResuelta = null;
        String errorCampo = null;
        Integer idEditando = envioEditando != null ? envioEditando.getId() : null;

        if (t != null && !entradaGuia.isEmpty()) {
            try {
                guiaResuelta = resolverGuiaEnvio(t);
                if (!esGuiaUnica(t.getId(), guiaResuelta)) {
                    errorCampo = "Esa guía ya está registrada para esta transportadora.";
                }
            } catch (IllegalArgumentException ex) {
                errorCampo = ex.getMessage();
            }
        }

        boolean remitenteValido = false;
        if (!remitente.isEmpty()) {
            try {
                PaqueteService.validarRemitenteObligatorio(remitente);
                remitenteValido = true;
            } catch (IllegalArgumentException ex) {
                if (errorCampo == null) {
                    errorCampo = ex.getMessage();
                }
            }
        }

        boolean destinatarioValido = false;
        if (!destinatario.isEmpty()) {
            try {
                PaqueteService.validarNombrePersonaObligatorio(destinatario, "destinatario");
                destinatarioValido = true;
            } catch (IllegalArgumentException ex) {
                if (errorCampo == null) {
                    errorCampo = ex.getMessage();
                }
            }
        }

        boolean personasDistintas = true;
        if (remitenteValido && destinatarioValido) {
            try {
                PaqueteService.validarRemitenteYDestinatarioDistintos(remitente, destinatario);
            } catch (IllegalArgumentException ex) {
                personasDistintas = false;
                if (errorCampo == null) {
                    errorCampo = ex.getMessage();
                }
            }
        }

        boolean cedulaValida = false;
        if (!docDest.isEmpty()) {
            try {
                String cedNorm = PaqueteService.validarCedulaObligatoria(docDest);
                if (destinatarioValido) {
                    PaqueteService.validarCedulaUnicaPorPersona(cedNorm, destinatario, idEditando, principal.getOperacionesCache());
                }
                cedulaValida = true;
            } catch (IllegalArgumentException ex) {
                if (errorCampo == null) {
                    errorCampo = ex.getMessage();
                }
            }
        }

        boolean telefonoValido = false;
        if (!telDest.isEmpty()) {
            try {
                String telNorm = PaqueteService.validarTelefonoObligatorio(telDest);
                if (destinatarioValido) {
                    PaqueteService.validarTelefonoUnicoPorPersona(telNorm, destinatario, idEditando, principal.getOperacionesCache());
                }
                telefonoValido = true;
            } catch (IllegalArgumentException ex) {
                if (errorCampo == null) {
                    errorCampo = ex.getMessage();
                }
            }
        }

        boolean paqueteValido = true;
        if (envioEditando == null) {
            String nomPaq = txtEnvioPaqueteNombre.getText() != null ? txtEnvioPaqueteNombre.getText().trim() : "";
            String descPaq = txtEnvioPaqueteDescripcion.getText() != null ? txtEnvioPaqueteDescripcion.getText().trim() : "";
            String cantPaq = txtEnvioPaqueteCantidad.getText() != null ? txtEnvioPaqueteCantidad.getText().trim() : "";
            paqueteValido = !nomPaq.isEmpty() && !descPaq.isEmpty();
            if (!cantPaq.isEmpty()) {
                try {
                    PaqueteService.validarCantidad(cantPaq);
                } catch (IllegalArgumentException ex) {
                    paqueteValido = false;
                    if (errorCampo == null) {
                        errorCampo = ex.getMessage();
                    }
                }
            } else {
                paqueteValido = false;
            }
        }

        if (errorCampo != null) {
            mostrarError(errorCampo);
        } else if (lblErrorPesoEnvio.isVisible() && esMensajeDeCampoFormulario(lblErrorPesoEnvio.getText())) {
            ocultarError();
        }

        boolean valido = t != null
                && guiaResuelta != null
                && errorCampo == null
                && remitenteValido
                && destinatarioValido
                && personasDistintas
                && cedulaValida
                && telefonoValido
                && paqueteValido
                && ultimoCalculoValido != null;
        btnGuardarEnvio.setDisable(!valido);
    }

    private boolean esMensajeDeCampoFormulario(String msg) {
        if (msg == null) {
            return false;
        }
        return msg.contains("guía")
                || msg.contains("prefijo")
                || msg.contains("cédula")
                || msg.contains("teléfono")
                || msg.contains("misma persona")
                || msg.contains("remitente")
                || msg.contains("destinatario")
                || msg.contains("cantidad");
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
            mostrarError("Esa guía ya está registrada para esta transportadora.");
            return;
        }

        String remitente;
        String destinatario;
        String obs = txtEnvioObservaciones.getText() != null ? txtEnvioObservaciones.getText().trim() : "";
        Integer idEditando = envioEditando != null ? envioEditando.getId() : null;

        try {
            remitente = PaqueteService.validarRemitenteObligatorio(txtEnvioRemitente.getText());
            destinatario = PaqueteService.validarNombrePersonaObligatorio(txtEnvioDestinatario.getText(), "destinatario");
            PaqueteService.validarRemitenteYDestinatarioDistintos(remitente, destinatario);
        } catch (IllegalArgumentException ex) {
            mostrarError(ex.getMessage());
            return;
        }

        String documentoDestinatario;
        try {
            documentoDestinatario = PaqueteService.validarCedulaObligatoria(txtEnvioDocumentoDest.getText());
            PaqueteService.validarCedulaUnicaPorPersona(documentoDestinatario, destinatario, idEditando, principal.getOperacionesCache());
        } catch (IllegalArgumentException ex) {
            mostrarError(ex.getMessage());
            return;
        }

        String telefono;
        try {
            telefono = PaqueteService.validarTelefonoObligatorio(txtEnvioTelefonoDest.getText());
            PaqueteService.validarTelefonoUnicoPorPersona(telefono, destinatario, idEditando, principal.getOperacionesCache());
        } catch (IllegalArgumentException ex) {
            mostrarError(ex.getMessage());
            return;
        }

        Paquete paqueteInicial = null;
        if (envioEditando == null) {
            String nomPaq;
            String descPaq;
            int cant;
            try {
                nomPaq = PaqueteService.normalizarNombreProducto(txtEnvioPaqueteNombre.getText(), Operacion.ENVIO);
                descPaq = PaqueteService.validarDescripcionPaquete(txtEnvioPaqueteDescripcion.getText(), Operacion.ENVIO);
                cant = PaqueteService.validarCantidad(txtEnvioPaqueteCantidad.getText());
            } catch (IllegalArgumentException ex) {
                mostrarError(ex.getMessage());
                return;
            }
            paqueteInicial = new Paquete();
            paqueteInicial.setNombreProducto(nomPaq);
            paqueteInicial.setCantidad(cant);
            paqueteInicial.setDescripcion(descPaq);
        }

        BigDecimal pesoReal;
        BigDecimal[] dimensiones;
        ResultadoCalculoTarifa resultadoFinal;
        try {
            pesoReal = ParserPeso.parsearKg(txtEnvioPeso.getText());
            dimensiones = leerDimensionesObligatorias();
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

        BigDecimal pesoFacturable = resultadoFinal.getPesoFacturableKg();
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
                op.setDocumentoDestinatario(documentoDestinatario);
                op.setTelefonoDestinatario(telefono);
                op.setPeso(pesoFacturable);
                op.setCosto(costoCalculado);
                op.setObservaciones(obs.isEmpty() ? null : obs);
                operacionDAO.insertarConPaquetes(op, Collections.singletonList(paqFinal));
            } else {
                editando.setIdTransportadora(t.getId());
                editando.setGuia(guia);
                editando.setRemitente(remitente);
                editando.setDestinatario(destinatario);
                editando.setDocumentoDestinatario(documentoDestinatario);
                editando.setTelefonoDestinatario(telefono);
                editando.setPeso(pesoFacturable);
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
        txtEnvioPesoVolumetrico.setText("-");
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
        txtEnvioDocumentoDest.setText(op.getDocumentoDestinatario() != null ? op.getDocumentoDestinatario() : "");
        txtEnvioTelefonoDest.setText(op.getTelefonoDestinatario() != null ? op.getTelefonoDestinatario() : "");
        ignorarEventosPeso = true;
        txtEnvioPeso.setText(op.getPeso() != null ? ParserPeso.formatearKg(op.getPeso()) : "");
        ignorarEventosPeso = false;
        txtEnvioObservaciones.setText(op.getObservaciones() != null ? op.getObservaciones() : "");
        txtEnvioLargo.clear();
        txtEnvioAncho.clear();
        txtEnvioAlto.clear();
        txtEnvioPesoVolumetrico.setText("-");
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
        txtEnvioDocumentoDest.clear();
        txtEnvioTelefonoDest.clear();
        ignorarEventosPeso = true;
        txtEnvioPeso.clear();
        ignorarEventosPeso = false;
        txtEnvioObservaciones.clear();
        txtEnvioLargo.clear();
        txtEnvioAncho.clear();
        txtEnvioAlto.clear();
        txtEnvioPesoVolumetrico.setText("-");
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
        String filtroTrans = cmbFiltroTransEnvios.getValue();
        String filtroEstado = cmbFiltroEstadoEnvios.getValue();

        List<Operacion> filtrados = new ArrayList<>();
        for (Operacion op : enviosBase) {
            if (filtroTrans != null && !TODAS.equals(filtroTrans)) {
                String nomTrans = principal.obtenerNombreTransportadora(op.getIdTransportadora());
                if (!filtroTrans.equals(nomTrans)) {
                    continue;
                }
            }
            if (filtroEstado != null && !TODOS.equals(filtroEstado) && !filtroEstado.equals(op.getEstado())) {
                continue;
            }
            if (!texto.isEmpty() && !coincideBusqueda(op, texto)) {
                continue;
            }
            filtrados.add(op);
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
        String cedula = PaqueteService.normalizarCedula(op.getDocumentoDestinatario());
        String busqCed = PaqueteService.normalizarCedula(txtBuscarEnvio.getText());
        return GuiaService.coincideGuia(op.getGuia(), txtBuscarEnvio.getText())
                || normalizarTexto(op.getRemitente()).contains(textoNormalizado)
                || normalizarTexto(op.getDestinatario()).contains(textoNormalizado)
                || (!busqCed.isEmpty() && !cedula.isEmpty() && cedula.contains(busqCed));
    }

    private static boolean textoVacio(TextField campo) {
        return campo == null || campo.getText() == null || campo.getText().trim().isEmpty();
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
        actualizandoFiltros = true;
        try {
            cmbFiltroTransEnvios.setValue(TODAS);
            cmbFiltroEstadoEnvios.setValue(TODOS);
            txtBuscarEnvio.clear();
        } finally {
            actualizandoFiltros = false;
        }
        aplicarFiltroEnviosEnMemoria();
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
