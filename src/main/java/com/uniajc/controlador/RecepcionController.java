package com.uniajc.controlador;

import com.uniajc.dao.OperacionDAO;
import com.uniajc.modelo.Operacion;
import com.uniajc.modelo.Paquete;
import com.uniajc.modelo.Transportadora;
import com.uniajc.servicios.GuiaService;
import com.uniajc.servicios.PaqueteService;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public class RecepcionController {

    private static final String TODOS = "TODOS";

    @FXML private ComboBox<String> cmbRecepcionTransportadora;
    @FXML private Label lblPrefijoRecepcion;
    @FXML private TextField txtRecepcionGuia;
    @FXML private TextField txtRecepcionRemitente;
    @FXML private TextField txtRecepcionDestinatario;
    @FXML private TextField txtRecepcionDocumentoDest;
    @FXML private TextField txtRecepcionTelefonoDest;
    @FXML private TextField txtRecepcionPaqueteNombre;
    @FXML private TextField txtRecepcionPaqueteDescripcion;
    @FXML private TextField txtRecepcionObservaciones;
    @FXML private Label lblNotaPaqueteRecepcion;
    @FXML private Label lblErrorRecepcion;
    @FXML private Button btnGuardarRecepcion;
    @FXML private Button btnEditarRecepcion;
    @FXML private Button btnEntregarRecepcion;
    @FXML private Button btnCancelarRecepcion;

    @FXML private ComboBox<String> cmbFiltroEstadoRecepcion;
    @FXML private TextField txtBuscarRecepcion;

    @FXML private TableView<Operacion> tblRecepciones;
    @FXML private TableColumn<Operacion, String> colRecFecha;
    @FXML private TableColumn<Operacion, String> colRecGuia;
    @FXML private TableColumn<Operacion, String> colRecTransportadora;
    @FXML private TableColumn<Operacion, String> colRecRemitente;
    @FXML private TableColumn<Operacion, String> colRecDestinatario;
    @FXML private TableColumn<Operacion, String> colRecDocumento;
    @FXML private TableColumn<Operacion, String> colRecTelefono;
    @FXML private TableColumn<Operacion, String> colRecReceptor;
    @FXML private TableColumn<Operacion, String> colRecEstado;

    private final OperacionDAO operacionDAO = new OperacionDAO();
    private final ObservableList<Operacion> listaRecepciones = FXCollections.observableArrayList();
    private List<Operacion> recepcionesBase = Collections.emptyList();
    private PrincipalController principal;
    private Operacion recepcionEditando = null;
    private String numeroGuiaOriginalEdicion = null;
    private boolean actualizandoFiltros = false;

    public void configurar(PrincipalController principal) {
        this.principal = principal;

        UIHelper.configurarTabla(tblRecepciones);

        cmbFiltroEstadoRecepcion.getItems().setAll(TODOS, Operacion.REGISTRADO, Operacion.ENTREGADO, Operacion.CANCELADO);
        cmbFiltroEstadoRecepcion.setValue(TODOS);

        colRecFecha.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getFecha() != null ? d.getValue().getFecha().format(UIHelper.FORMATO_FECHA) : ""));
        colRecGuia.setCellValueFactory(new PropertyValueFactory<>("guia"));
        colRecTransportadora.setCellValueFactory(d -> new SimpleStringProperty(
                principal.obtenerNombreTransportadora(d.getValue().getIdTransportadora())));
        colRecRemitente.setCellValueFactory(new PropertyValueFactory<>("remitente"));
        colRecDestinatario.setCellValueFactory(new PropertyValueFactory<>("destinatario"));
        colRecDocumento.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getDocumentoDestinatario() != null && !d.getValue().getDocumentoDestinatario().isBlank()
                        ? d.getValue().getDocumentoDestinatario() : "-"));
        colRecTelefono.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getTelefonoDestinatario() != null ? d.getValue().getTelefonoDestinatario() : "-"));
        colRecReceptor.setCellValueFactory(d -> {
            Operacion op = d.getValue();
            if (op.getNombreReceptor() != null && !op.getNombreReceptor().isBlank()) {
                String doc = op.getDocumentoReceptor() != null ? " (" + op.getDocumentoReceptor() + ")" : "";
                return new SimpleStringProperty(op.getNombreReceptor() + doc);
            }
            return new SimpleStringProperty("-");
        });
        colRecEstado.setCellValueFactory(new PropertyValueFactory<>("estado"));

        UIHelper.configurarColumnaEstadoOperacion(colRecEstado);
        tblRecepciones.setItems(listaRecepciones);

        cmbRecepcionTransportadora.valueProperty().addListener((obs, o, n) ->
                actualizarEtiquetaPrefijo(principal.buscarTransportadoraPorNombre(n)));
        txtBuscarRecepcion.textProperty().addListener((obs, o, n) -> {
            if (!actualizandoFiltros) {
                aplicarFiltroRecepcionesEnMemoria();
            }
        });
        cmbFiltroEstadoRecepcion.valueProperty().addListener((obs, o, n) -> {
            if (!actualizandoFiltros) {
                aplicarFiltroRecepcionesEnMemoria();
            }
        });
    }

    public void actualizarTransportadoras(List<Transportadora> transportadoras) {
        String seleccionada = cmbRecepcionTransportadora.getValue();
        cmbRecepcionTransportadora.getItems().clear();
        for (Transportadora t : transportadoras) {
            if (t.soportaRecepciones()) {
                cmbRecepcionTransportadora.getItems().add(t.getNombre());
            }
        }
        if (seleccionada != null && cmbRecepcionTransportadora.getItems().contains(seleccionada)) {
            cmbRecepcionTransportadora.setValue(seleccionada);
        } else if (!cmbRecepcionTransportadora.getItems().isEmpty()) {
            cmbRecepcionTransportadora.setValue(cmbRecepcionTransportadora.getItems().get(0));
        }
        actualizarEtiquetaPrefijo(principal.buscarTransportadoraPorNombre(cmbRecepcionTransportadora.getValue()));
        tblRecepciones.refresh();
    }

    public void actualizarOperaciones(List<Operacion> todas) {
        List<Operacion> recepciones = new ArrayList<>();
        if (todas != null) {
            for (Operacion op : todas) {
                if (op.esRecepcion()) {
                    recepciones.add(op);
                }
            }
        }
        recepcionesBase = List.copyOf(recepciones);
        aplicarFiltroRecepcionesEnMemoria();
    }

    private void actualizarEtiquetaPrefijo(Transportadora t) {
        String prefijo = t != null ? t.obtenerPrefijoEfectivo() : "";
        if (lblPrefijoRecepcion != null) {
            lblPrefijoRecepcion.setText(!prefijo.isEmpty() ? prefijo + "-" : "-");
        }
        if (txtRecepcionGuia != null && !prefijo.isEmpty()) {
            txtRecepcionGuia.setPromptText(GuiaService.promptNumeroPorPrefijo(prefijo));
        }
    }

    private String resolverGuiaRecepcion(Transportadora t) {
        String entrada = txtRecepcionGuia.getText() != null ? txtRecepcionGuia.getText().trim() : "";
        if (recepcionEditando != null
                && recepcionEditando.getIdTransportadora() == t.getId()
                && numeroGuiaOriginalEdicion != null
                && numeroGuiaOriginalEdicion.equalsIgnoreCase(entrada)) {
            return recepcionEditando.getGuia();
        }
        return GuiaService.construirYValidar(t.obtenerPrefijoEfectivo(), entrada);
    }

    private boolean esGuiaUnicaRecepcion(int idTransportadora, String guia) {
        for (Operacion op : principal.getOperacionesCache()) {
            if (recepcionEditando != null && op.getId() == recepcionEditando.getId()) {
                continue;
            }
            if (op.getIdTransportadora() == idTransportadora
                    && op.esRecepcion()
                    && guia.equalsIgnoreCase(op.getGuia())) {
                return false;
            }
        }
        return true;
    }

    @FXML
    private void guardarRecepcion() {
        ocultarError();

        Transportadora t = principal.buscarTransportadoraPorNombre(cmbRecepcionTransportadora.getValue());
        if (t == null) {
            mostrarError("Seleccione una transportadora.");
            return;
        }
        if (!t.soportaRecepciones()) {
            mostrarError("La transportadora seleccionada no está habilitada para recepciones.");
            return;
        }

        String guia;
        try {
            guia = resolverGuiaRecepcion(t);
        } catch (IllegalArgumentException ex) {
            mostrarError(ex.getMessage());
            return;
        }
        if (!esGuiaUnicaRecepcion(t.getId(), guia)) {
            mostrarError("Esa guía ya está registrada para esta transportadora.");
            return;
        }

        String remitente;
        String destinatario;
        String docEntrada = txtRecepcionDocumentoDest.getText() != null ? txtRecepcionDocumentoDest.getText().trim() : "";
        String obs = txtRecepcionObservaciones.getText() != null ? txtRecepcionObservaciones.getText().trim() : "";
        Integer idEditando = recepcionEditando != null ? recepcionEditando.getId() : null;

        try {
            remitente = PaqueteService.validarRemitenteObligatorio(txtRecepcionRemitente.getText());
            destinatario = PaqueteService.validarNombrePersonaObligatorio(txtRecepcionDestinatario.getText(), "destinatario");
            PaqueteService.validarRemitenteYDestinatarioDistintos(remitente, destinatario);
        } catch (IllegalArgumentException ex) {
            mostrarError(ex.getMessage());
            return;
        }

        String documentoDestinatario;
        try {
            documentoDestinatario = PaqueteService.validarCedulaObligatoria(docEntrada);
            PaqueteService.validarCedulaUnicaPorPersona(documentoDestinatario, destinatario, idEditando, principal.getOperacionesCache());
        } catch (IllegalArgumentException ex) {
            mostrarError(ex.getMessage());
            return;
        }

        String telefono;
        try {
            telefono = PaqueteService.validarTelefonoObligatorio(txtRecepcionTelefonoDest.getText());
            PaqueteService.validarTelefonoUnicoPorPersona(telefono, destinatario, idEditando, principal.getOperacionesCache());
        } catch (IllegalArgumentException ex) {
            mostrarError(ex.getMessage());
            return;
        }

        Paquete paqueteRecepcion = null;
        if (recepcionEditando == null) {
            String nombreProducto;
            String descPaq;
            try {
                nombreProducto = PaqueteService.normalizarNombreProducto(
                        txtRecepcionPaqueteNombre.getText(), Operacion.RECEPCION);
                descPaq = PaqueteService.validarDescripcionPaquete(
                        txtRecepcionPaqueteDescripcion.getText(), Operacion.RECEPCION);
            } catch (IllegalArgumentException ex) {
                mostrarError(ex.getMessage());
                return;
            }
            paqueteRecepcion = new Paquete();
            paqueteRecepcion.setNombreProducto(nombreProducto);
            paqueteRecepcion.setCantidad(1);
            paqueteRecepcion.setDescripcion(descPaq);
        }

        int idUsuario = UIHelper.obtenerIdUsuarioActual();
        Operacion editando = recepcionEditando;
        Paquete paqFinal = paqueteRecepcion;
        String remFinal = remitente;

        btnGuardarRecepcion.setDisable(true);
        principal.ejecutarEscrituraAsync(() -> {
            if (editando == null) {
                Operacion op = new Operacion();
                op.setIdTransportadora(t.getId());
                op.setIdUsuario(idUsuario);
                op.setTipo(Operacion.RECEPCION);
                op.setGuia(guia);
                op.setRemitente(remFinal);
                op.setDestinatario(destinatario);
                op.setDocumentoDestinatario(documentoDestinatario);
                op.setTelefonoDestinatario(telefono);
                op.setObservaciones(obs.isEmpty() ? null : obs);
                operacionDAO.insertarConPaquetes(op, Collections.singletonList(paqFinal));
            } else {
                editando.setIdTransportadora(t.getId());
                editando.setGuia(guia);
                editando.setRemitente(remFinal);
                editando.setDestinatario(destinatario);
                editando.setDocumentoDestinatario(documentoDestinatario);
                editando.setTelefonoDestinatario(telefono);
                editando.setObservaciones(obs.isEmpty() ? null : obs);
                operacionDAO.actualizar(editando);
            }
        }, () -> {
            limpiarCamposRecepcion();
            principal.refrescarOperacionesYPaquetesAsync();
        }, () -> btnGuardarRecepcion.setDisable(false), "Error al guardar recepción");
    }

    private void habilitarCamposProducto(boolean habilitar) {
        txtRecepcionPaqueteNombre.setDisable(!habilitar);
        txtRecepcionPaqueteDescripcion.setDisable(!habilitar);
        UIHelper.mostrarVisible(lblNotaPaqueteRecepcion, !habilitar);
    }

    @FXML
    private void cargarRecepcionSeleccionada() {
        Operacion op = tblRecepciones.getSelectionModel().getSelectedItem();
        if (op == null) {
            UIHelper.mostrarMensaje("Selección requerida", "Seleccione una recepción de la tabla.");
            return;
        }
        recepcionEditando = op;
        String nombreTrans = principal.obtenerNombreTransportadora(op.getIdTransportadora());
        cmbRecepcionTransportadora.setValue(nombreTrans);
        Transportadora t = principal.buscarTransportadoraPorNombre(nombreTrans);
        actualizarEtiquetaPrefijo(t);
        String prefijo = t != null ? t.obtenerPrefijoEfectivo() : "";
        String numSeparado = GuiaService.separarNumero(op.getGuia(), prefijo);
        numeroGuiaOriginalEdicion = numSeparado;
        txtRecepcionGuia.setText(numSeparado);
        txtRecepcionRemitente.setText(op.getRemitente());
        txtRecepcionDestinatario.setText(op.getDestinatario());
        txtRecepcionDocumentoDest.setText(op.getDocumentoDestinatario() != null ? op.getDocumentoDestinatario() : "");
        txtRecepcionTelefonoDest.setText(op.getTelefonoDestinatario() != null ? op.getTelefonoDestinatario() : "");
        txtRecepcionObservaciones.setText(op.getObservaciones() != null ? op.getObservaciones() : "");
        txtRecepcionPaqueteNombre.clear();
        txtRecepcionPaqueteDescripcion.clear();
        habilitarCamposProducto(false);
    }

    @FXML
    private void limpiarCamposRecepcion() {
        recepcionEditando = null;
        numeroGuiaOriginalEdicion = null;
        txtRecepcionGuia.clear();
        txtRecepcionRemitente.clear();
        txtRecepcionDestinatario.clear();
        txtRecepcionDocumentoDest.clear();
        txtRecepcionTelefonoDest.clear();
        txtRecepcionPaqueteNombre.clear();
        txtRecepcionPaqueteDescripcion.clear();
        txtRecepcionObservaciones.clear();
        habilitarCamposProducto(true);
        ocultarError();
    }

    @FXML
    private void entregarRecepcionSeleccionada() {
        Operacion op = tblRecepciones.getSelectionModel().getSelectedItem();
        if (op == null) {
            UIHelper.mostrarMensaje("Selección requerida", "Seleccione una recepción de la tabla.");
            return;
        }
        if (!op.puedeCambiarEstado()) {
            UIHelper.mostrarError("Recepción cerrada", "Solo se pueden entregar recepciones en estado REGISTRADO.");
            return;
        }
        Optional<UIHelper.DatosEntrega> datos = UIHelper.solicitarDatosEntrega(op);
        if (datos.isEmpty()) {
            return;
        }
        UIHelper.DatosEntrega entrega = datos.get();
        int idOp = op.getId();
        int idUsuario = UIHelper.obtenerIdUsuarioActual();

        btnEntregarRecepcion.setDisable(true);
        principal.ejecutarEscrituraAsync(
                () -> {
                    if (!operacionDAO.registrarEntregaConObservacion(
                            idOp, entrega.nombreReceptor(), entrega.documentoReceptor(),
                            idUsuario, entrega.notaVerificacion())) {
                        throw new IllegalStateException("No se pudo confirmar la entrega.");
                    }
                },
                principal::cargarOperacionesAsync,
                () -> btnEntregarRecepcion.setDisable(false),
                "Error al confirmar entrega"
        );
    }

    @FXML
    private void cancelarRecepcionSeleccionada() {
        Operacion op = tblRecepciones.getSelectionModel().getSelectedItem();
        if (op == null) {
            UIHelper.mostrarMensaje("Selección requerida", "Seleccione una recepción de la tabla.");
            return;
        }
        if (!op.puedeCambiarEstado()) {
            UIHelper.mostrarError("Recepción cerrada", "Solo se pueden cancelar recepciones en estado REGISTRADO.");
            return;
        }
        if (!UIHelper.confirmar("Cancelar Recepción", "¿Confirma cancelar la recepción " + op.getGuia() + "?")) {
            return;
        }
        int idOp = op.getId();
        btnCancelarRecepcion.setDisable(true);
        principal.ejecutarEscrituraAsync(
                () -> {
                    if (!operacionDAO.cancelar(idOp)) {
                        throw new IllegalStateException("No se pudo cancelar la recepción.");
                    }
                },
                principal::cargarOperacionesAsync,
                () -> btnCancelarRecepcion.setDisable(false),
                "Error al cancelar recepción"
        );
    }

    private void aplicarFiltroRecepcionesEnMemoria() {
        Operacion seleccionada = tblRecepciones.getSelectionModel().getSelectedItem();
        Integer idSeleccionado = seleccionada != null ? seleccionada.getId() : null;

        String texto = normalizarTexto(txtBuscarRecepcion.getText());
        String filtroEstado = cmbFiltroEstadoRecepcion.getValue();

        List<Operacion> filtradas = new ArrayList<>();
        for (Operacion op : recepcionesBase) {
            if (filtroEstado != null && !TODOS.equals(filtroEstado) && !filtroEstado.equals(op.getEstado())) {
                continue;
            }
            if (texto.isEmpty() || coincideBusqueda(op, texto)) {
                filtradas.add(op);
            }
        }
        listaRecepciones.setAll(filtradas);
        if (idSeleccionado != null) {
            for (Operacion op : listaRecepciones) {
                if (op.getId() == idSeleccionado) {
                    tblRecepciones.getSelectionModel().select(op);
                    break;
                }
            }
        }
    }

    private boolean coincideBusqueda(Operacion op, String textoNormalizado) {
        String cedula = PaqueteService.normalizarCedula(op.getDocumentoDestinatario());
        String busqCed = PaqueteService.normalizarCedula(txtBuscarRecepcion.getText());
        return GuiaService.coincideGuia(op.getGuia(), txtBuscarRecepcion.getText())
                || normalizarTexto(op.getRemitente()).contains(textoNormalizado)
                || normalizarTexto(op.getDestinatario()).contains(textoNormalizado)
                || normalizarTexto(op.getTelefonoDestinatario()).contains(textoNormalizado)
                || (!busqCed.isEmpty() && !cedula.isEmpty() && cedula.contains(busqCed));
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
    private void limpiarFiltroRecepciones() {
        actualizandoFiltros = true;
        try {
            cmbFiltroEstadoRecepcion.setValue(TODOS);
            txtBuscarRecepcion.clear();
        } finally {
            actualizandoFiltros = false;
        }
        aplicarFiltroRecepcionesEnMemoria();
    }

    private void mostrarError(String msg) {
        lblErrorRecepcion.setText(msg);
        UIHelper.mostrarVisible(lblErrorRecepcion, true);
    }

    private void ocultarError() {
        lblErrorRecepcion.setText("");
        UIHelper.mostrarVisible(lblErrorRecepcion, false);
    }
}
