package com.uniajc.controlador;

import com.uniajc.dao.PaqueteDAO;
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
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PaquetesController {

    private static final String TODAS = "TODAS";
    private static final String SIN_PAQUETE = "(sin paquete)";

    public record FilaPaquete(Operacion operacion, Paquete paquete) {
        public Integer idPaquete() {
            return paquete != null ? paquete.getId() : null;
        }
    }

    @FXML private VBox panelEdicionPaquete;
    @FXML private Label lblTituloEdicionPaquete;
    @FXML private Label lblErrorPaquete;
    @FXML private ComboBox<Operacion> cmbEditGuia;
    @FXML private TextField txtEditProducto;
    @FXML private TextField txtEditCantidad;
    @FXML private TextField txtEditDescripcion;
    @FXML private Button btnGuardarEdicionPaquete;

    @FXML private TabPane tabPanePaquetes;
    @FXML private Tab tabEnvios;
    @FXML private Tab tabRecepcion;

    @FXML private ComboBox<String> cmbFiltroTransEnvios;
    @FXML private TextField txtFiltroGuiaEnvios;
    @FXML private TextField txtFiltroPersonaEnvios;
    @FXML private Button btnEditarPaqEnvio;
    @FXML private Button btnEliminarPaqEnvio;
    @FXML private TableView<FilaPaquete> tblPaquetesEnvios;
    @FXML private TableColumn<FilaPaquete, String> colEnvGuia;
    @FXML private TableColumn<FilaPaquete, String> colEnvTrans;
    @FXML private TableColumn<FilaPaquete, String> colEnvPersona;
    @FXML private TableColumn<FilaPaquete, String> colEnvProducto;
    @FXML private TableColumn<FilaPaquete, String> colEnvDescripcion;
    @FXML private TableColumn<FilaPaquete, String> colEnvCantidad;
    @FXML private TableColumn<FilaPaquete, String> colEnvEstado;

    @FXML private ComboBox<String> cmbFiltroTransRecepcion;
    @FXML private TextField txtFiltroGuiaRecepcion;
    @FXML private TextField txtFiltroPersonaRecepcion;
    @FXML private Button btnEditarPaqRec;
    @FXML private Button btnEliminarPaqRec;
    @FXML private TableView<FilaPaquete> tblPaquetesRecepcion;
    @FXML private TableColumn<FilaPaquete, String> colRecGuia;
    @FXML private TableColumn<FilaPaquete, String> colRecTrans;
    @FXML private TableColumn<FilaPaquete, String> colRecDestinatario;
    @FXML private TableColumn<FilaPaquete, String> colRecCedula;
    @FXML private TableColumn<FilaPaquete, String> colRecProducto;
    @FXML private TableColumn<FilaPaquete, String> colRecDescripcion;
    @FXML private TableColumn<FilaPaquete, String> colRecCantidad;
    @FXML private TableColumn<FilaPaquete, String> colRecEstado;

    private final PaqueteDAO paqueteDAO = new PaqueteDAO();
    private final ObservableList<FilaPaquete> filasEnvios = FXCollections.observableArrayList();
    private final ObservableList<FilaPaquete> filasRecepcion = FXCollections.observableArrayList();

    private List<Operacion> operacionesCache = Collections.emptyList();
    private List<Paquete> paquetesCache = Collections.emptyList();
    private List<FilaPaquete> baseEnvios = Collections.emptyList();
    private List<FilaPaquete> baseRecepcion = Collections.emptyList();

    private PrincipalController principal;
    private FilaPaquete filaEditando = null;
    private String tipoTabEditando = null;
    private boolean actualizandoFiltrosEnvios = false;
    private boolean actualizandoFiltrosRecepcion = false;

    public void configurar(PrincipalController principal) {
        this.principal = principal;

        cmbFiltroTransEnvios.getItems().setAll(TODAS);
        cmbFiltroTransEnvios.setValue(TODAS);
        cmbFiltroTransRecepcion.getItems().setAll(TODAS);
        cmbFiltroTransRecepcion.setValue(TODAS);

        configurarTablaEnvios();
        configurarTablaRecepcion();
        configurarListenersFiltros();
    }

    private void configurarTablaEnvios() {
        UIHelper.configurarTabla(tblPaquetesEnvios);
        colEnvGuia.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().operacion().getGuia()));
        colEnvTrans.setCellValueFactory(d -> new SimpleStringProperty(
                principal.obtenerNombreTransportadora(d.getValue().operacion().getIdTransportadora())));
        colEnvPersona.setCellValueFactory(d -> {
            Operacion op = d.getValue().operacion();
            String rem = op.getRemitente() != null ? op.getRemitente() : "-";
            String dest = op.getDestinatario() != null ? op.getDestinatario() : "-";
            return new SimpleStringProperty(rem + " → " + dest);
        });
        colEnvProducto.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().paquete() != null ? d.getValue().paquete().getNombreProducto() : SIN_PAQUETE));
        colEnvDescripcion.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().paquete() != null && d.getValue().paquete().getDescripcion() != null
                        && !d.getValue().paquete().getDescripcion().isBlank()
                        ? d.getValue().paquete().getDescripcion() : "-"));
        colEnvCantidad.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().paquete() != null ? String.valueOf(d.getValue().paquete().getCantidad()) : "-"));
        colEnvEstado.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().operacion().getEstado()));
        UIHelper.configurarColumnaEstadoOperacion(colEnvEstado);
        tblPaquetesEnvios.setItems(filasEnvios);
    }

    private void configurarTablaRecepcion() {
        UIHelper.configurarTabla(tblPaquetesRecepcion);
        colRecGuia.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().operacion().getGuia()));
        colRecTrans.setCellValueFactory(d -> new SimpleStringProperty(
                principal.obtenerNombreTransportadora(d.getValue().operacion().getIdTransportadora())));
        colRecDestinatario.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().operacion().getDestinatario() != null ? d.getValue().operacion().getDestinatario() : "-"));
        colRecCedula.setCellValueFactory(d -> {
            String doc = d.getValue().operacion().getDocumentoDestinatario();
            return new SimpleStringProperty(doc != null && !doc.isBlank() ? doc : "-");
        });
        colRecProducto.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().paquete() != null ? d.getValue().paquete().getNombreProducto() : SIN_PAQUETE));
        colRecDescripcion.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().paquete() != null && d.getValue().paquete().getDescripcion() != null
                        && !d.getValue().paquete().getDescripcion().isBlank()
                        ? d.getValue().paquete().getDescripcion() : "-"));
        colRecCantidad.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().paquete() != null ? String.valueOf(d.getValue().paquete().getCantidad()) : "-"));
        colRecEstado.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().operacion().getEstado()));
        UIHelper.configurarColumnaEstadoOperacion(colRecEstado);
        tblPaquetesRecepcion.setItems(filasRecepcion);
    }

    private void configurarListenersFiltros() {
        cmbFiltroTransEnvios.valueProperty().addListener((obs, o, n) -> {
            if (!actualizandoFiltrosEnvios) {
                aplicarFiltrosEnvios();
            }
        });
        txtFiltroGuiaEnvios.textProperty().addListener((obs, o, n) -> {
            if (!actualizandoFiltrosEnvios) {
                aplicarFiltrosEnvios();
            }
        });
        txtFiltroPersonaEnvios.textProperty().addListener((obs, o, n) -> {
            if (!actualizandoFiltrosEnvios) {
                aplicarFiltrosEnvios();
            }
        });

        cmbFiltroTransRecepcion.valueProperty().addListener((obs, o, n) -> {
            if (!actualizandoFiltrosRecepcion) {
                aplicarFiltrosRecepcion();
            }
        });
        txtFiltroGuiaRecepcion.textProperty().addListener((obs, o, n) -> {
            if (!actualizandoFiltrosRecepcion) {
                aplicarFiltrosRecepcion();
            }
        });
        txtFiltroPersonaRecepcion.textProperty().addListener((obs, o, n) -> {
            if (!actualizandoFiltrosRecepcion) {
                aplicarFiltrosRecepcion();
            }
        });
    }

    public void actualizarTransportadoras(List<Transportadora> transportadoras) {
        actualizarComboTransportadoras(cmbFiltroTransEnvios, transportadoras, true);
        actualizarComboTransportadoras(cmbFiltroTransRecepcion, transportadoras, false);
        tblPaquetesEnvios.refresh();
        tblPaquetesRecepcion.refresh();
    }

    private void actualizarComboTransportadoras(ComboBox<String> combo, List<Transportadora> transportadoras, boolean soloEnvios) {
        String previo = combo.getValue();
        boolean esEnvios = soloEnvios;
        if (esEnvios) {
            actualizandoFiltrosEnvios = true;
        } else {
            actualizandoFiltrosRecepcion = true;
        }
        try {
            List<String> items = new ArrayList<>();
            items.add(TODAS);
            if (transportadoras != null) {
                for (Transportadora t : transportadoras) {
                    if ((soloEnvios && t.soportaEnvios()) || (!soloEnvios && t.soportaRecepciones())) {
                        items.add(t.getNombre());
                    }
                }
            }
            combo.getItems().setAll(items);
            if (previo != null && items.contains(previo)) {
                combo.setValue(previo);
            } else {
                combo.setValue(TODAS);
            }
        } finally {
            if (esEnvios) {
                actualizandoFiltrosEnvios = false;
            } else {
                actualizandoFiltrosRecepcion = false;
            }
        }
    }

    public void actualizarOperaciones(List<Operacion> operaciones) {
        this.operacionesCache = operaciones != null ? List.copyOf(operaciones) : Collections.emptyList();
        reconstruirFilasEnMemoria();
    }

    public void actualizarPaquetes(List<Paquete> paquetes) {
        this.paquetesCache = paquetes != null ? List.copyOf(paquetes) : Collections.emptyList();
        reconstruirFilasEnMemoria();
    }

    private void reconstruirFilasEnMemoria() {
        Map<Integer, List<Paquete>> paquetesPorOperacion = new HashMap<>();
        for (Paquete p : paquetesCache) {
            paquetesPorOperacion.computeIfAbsent(p.getIdOperacion(), k -> new ArrayList<>()).add(p);
        }

        List<FilaPaquete> envios = new ArrayList<>();
        List<FilaPaquete> recepciones = new ArrayList<>();

        for (Operacion op : operacionesCache) {
            List<Paquete> paqs = paquetesPorOperacion.get(op.getId());
            List<FilaPaquete> destino = op.esEnvio() ? envios : recepciones;
            if (paqs == null || paqs.isEmpty()) {
                destino.add(new FilaPaquete(op, null));
            } else {
                for (Paquete p : paqs) {
                    destino.add(new FilaPaquete(op, p));
                }
            }
        }

        baseEnvios = List.copyOf(envios);
        baseRecepcion = List.copyOf(recepciones);
        aplicarFiltrosEnvios();
        aplicarFiltrosRecepcion();
    }

    private void aplicarFiltrosEnvios() {
        FilaPaquete prev = tblPaquetesEnvios.getSelectionModel().getSelectedItem();
        String trans = cmbFiltroTransEnvios.getValue();
        String guia = txtFiltroGuiaEnvios.getText();
        String persona = txtFiltroPersonaEnvios.getText();

        List<FilaPaquete> filtradas = filtrarFilas(baseEnvios, Operacion.ENVIO, trans, guia, persona);
        filasEnvios.setAll(filtradas);
        restaurarSeleccion(tblPaquetesEnvios, filtradas, prev);
    }

    private void aplicarFiltrosRecepcion() {
        FilaPaquete prev = tblPaquetesRecepcion.getSelectionModel().getSelectedItem();
        String trans = cmbFiltroTransRecepcion.getValue();
        String guia = txtFiltroGuiaRecepcion.getText();
        String persona = txtFiltroPersonaRecepcion.getText();

        List<FilaPaquete> filtradas = filtrarFilas(baseRecepcion, Operacion.RECEPCION, trans, guia, persona);
        filasRecepcion.setAll(filtradas);
        restaurarSeleccion(tblPaquetesRecepcion, filtradas, prev);
    }

    private List<FilaPaquete> filtrarFilas(List<FilaPaquete> base, String tipoTab,
                                           String filtroTrans, String filtroGuia, String filtroPersona) {
        List<FilaPaquete> res = new ArrayList<>();
        for (FilaPaquete fila : base) {
            Operacion op = fila.operacion();
            if (filtroTrans != null && !TODAS.equals(filtroTrans)) {
                String nombreTrans = principal.obtenerNombreTransportadora(op.getIdTransportadora());
                if (!filtroTrans.equals(nombreTrans)) {
                    continue;
                }
            }
            if (filtroGuia != null && !filtroGuia.isBlank() && !GuiaService.coincideGuia(op.getGuia(), filtroGuia)) {
                continue;
            }
            if (filtroPersona != null && !filtroPersona.isBlank()
                    && !PaqueteService.coincidePersonaOCedula(filtroPersona, tipoTab, op)) {
                continue;
            }
            res.add(fila);
        }
        return res;
    }

    private void restaurarSeleccion(TableView<FilaPaquete> tabla, List<FilaPaquete> filas, FilaPaquete previa) {
        if (previa == null) {
            return;
        }
        for (FilaPaquete f : filas) {
            boolean mismaOp = f.operacion().getId() == previa.operacion().getId();
            boolean mismoPaq = (previa.idPaquete() == null && f.idPaquete() == null)
                    || (previa.idPaquete() != null && previa.idPaquete().equals(f.idPaquete()));
            if (mismaOp && mismoPaq) {
                tabla.getSelectionModel().select(f);
                break;
            }
        }
    }

    @FXML
    private void limpiarFiltrosEnvios() {
        actualizandoFiltrosEnvios = true;
        try {
            cmbFiltroTransEnvios.setValue(TODAS);
            txtFiltroGuiaEnvios.clear();
            txtFiltroPersonaEnvios.clear();
        } finally {
            actualizandoFiltrosEnvios = false;
        }
        aplicarFiltrosEnvios();
    }

    @FXML
    private void limpiarFiltrosRecepcion() {
        actualizandoFiltrosRecepcion = true;
        try {
            cmbFiltroTransRecepcion.setValue(TODAS);
            txtFiltroGuiaRecepcion.clear();
            txtFiltroPersonaRecepcion.clear();
        } finally {
            actualizandoFiltrosRecepcion = false;
        }
        aplicarFiltrosRecepcion();
    }

    @FXML
    private void cargarPaqueteEnvioSeleccionado() {
        cargarFilaParaEditar(tblPaquetesEnvios.getSelectionModel().getSelectedItem(), Operacion.ENVIO);
    }

    @FXML
    private void cargarPaqueteRecepcionSeleccionado() {
        cargarFilaParaEditar(tblPaquetesRecepcion.getSelectionModel().getSelectedItem(), Operacion.RECEPCION);
    }

    private void cargarFilaParaEditar(FilaPaquete fila, String tipoTab) {
        if (fila == null) {
            UIHelper.mostrarMensaje("Selección requerida", "Seleccione una fila de la tabla para editar.");
            return;
        }
        ocultarError();
        this.filaEditando = fila;
        this.tipoTabEditando = tipoTab;

        List<Operacion> guiasDisponibles = PaqueteService.guiasDisponiblesParaReasignar(
                tipoTab, fila.operacion().getId(), operacionesCache, paquetesCache);
        cmbEditGuia.getItems().setAll(guiasDisponibles);
        cmbEditGuia.setValue(fila.operacion());

        if (fila.paquete() != null) {
            lblTituloEdicionPaquete.setText("Editar Paquete — Guía " + fila.operacion().getGuia());
            txtEditProducto.setText(fila.paquete().getNombreProducto());
            txtEditCantidad.setText(String.valueOf(fila.paquete().getCantidad()));
            txtEditDescripcion.setText(fila.paquete().getDescripcion() != null ? fila.paquete().getDescripcion() : "");
        } else {
            lblTituloEdicionPaquete.setText("Completar Paquete — Guía " + fila.operacion().getGuia());
            txtEditProducto.clear();
            txtEditCantidad.setText("1");
            txtEditDescripcion.clear();
        }

        UIHelper.mostrarVisible(panelEdicionPaquete, true);
        txtEditProducto.requestFocus();
    }

    @FXML
    private void guardarEdicionPaquete() {
        ocultarError();
        if (filaEditando == null || tipoTabEditando == null) {
            return;
        }
        Operacion opDestino = cmbEditGuia.getValue();
        if (opDestino == null) {
            mostrarError("Seleccione una guía asociada.");
            return;
        }
        if (!tipoTabEditando.equals(opDestino.getTipo())) {
            mostrarError("Solo puede asignar el paquete a una guía del mismo tipo (" + tipoTabEditando + ").");
            return;
        }

        String nombreProducto;
        String desc;
        int cantidad;
        try {
            nombreProducto = PaqueteService.normalizarNombreProducto(txtEditProducto.getText(), tipoTabEditando);
            desc = PaqueteService.validarDescripcionPaquete(txtEditDescripcion.getText(), tipoTabEditando);
            cantidad = PaqueteService.validarCantidad(txtEditCantidad.getText());
        } catch (IllegalArgumentException ex) {
            mostrarError(ex.getMessage());
            return;
        }

        Paquete paqueteOriginal = filaEditando.paquete();
        Integer idPaqueteActual = paqueteOriginal != null ? paqueteOriginal.getId() : null;
        int idOperacionOriginal = filaEditando.operacion().getId();
        int idOperacionDestino = opDestino.getId();

        try {
            PaqueteService.validarUnaGuiaUnPaquete(idOperacionDestino, idPaqueteActual, idOperacionOriginal, paquetesCache);
        } catch (IllegalStateException ex) {
            mostrarError(ex.getMessage());
            return;
        }

        String descFinal = desc;
        btnGuardarEdicionPaquete.setDisable(true);
        principal.ejecutarEscrituraAsync(() -> {
            List<Paquete> enDestino = paqueteDAO.listarPorOperacion(idOperacionDestino);
            PaqueteService.validarUnaGuiaUnPaquete(idOperacionDestino, idPaqueteActual, idOperacionOriginal, enDestino);

            if (paqueteOriginal == null) {
                Paquete nuevo = new Paquete();
                nuevo.setIdOperacion(idOperacionDestino);
                nuevo.setNombreProducto(nombreProducto);
                nuevo.setCantidad(cantidad);
                nuevo.setDescripcion(descFinal);
                paqueteDAO.insertar(nuevo);
            } else {
                paqueteOriginal.setIdOperacion(idOperacionDestino);
                paqueteOriginal.setNombreProducto(nombreProducto);
                paqueteOriginal.setCantidad(cantidad);
                paqueteOriginal.setDescripcion(descFinal);
                paqueteDAO.actualizar(paqueteOriginal);
            }
        }, () -> {
            cancelarEdicionPaquete();
            principal.refrescarOperacionesYPaquetesAsync();
        }, () -> btnGuardarEdicionPaquete.setDisable(false), "Error al guardar cambios del paquete");
    }

    @FXML
    private void cancelarEdicionPaquete() {
        filaEditando = null;
        tipoTabEditando = null;
        txtEditProducto.clear();
        txtEditCantidad.setText("1");
        txtEditDescripcion.clear();
        cmbEditGuia.getItems().clear();
        ocultarError();
        UIHelper.mostrarVisible(panelEdicionPaquete, false);
    }

    @FXML
    private void eliminarPaqueteEnvioSeleccionado() {
        eliminarFilaSeleccionada(tblPaquetesEnvios.getSelectionModel().getSelectedItem(), btnEliminarPaqEnvio);
    }

    @FXML
    private void eliminarPaqueteRecepcionSeleccionado() {
        eliminarFilaSeleccionada(tblPaquetesRecepcion.getSelectionModel().getSelectedItem(), btnEliminarPaqRec);
    }

    private void eliminarFilaSeleccionada(FilaPaquete fila, Button botonOrigen) {
        if (fila == null) {
            UIHelper.mostrarMensaje("Selección requerida", "Seleccione una fila de la tabla.");
            return;
        }
        if (fila.paquete() == null) {
            UIHelper.mostrarMensaje("Sin paquete", "La guía " + fila.operacion().getGuia() + " no tiene un paquete registrado para eliminar.");
            return;
        }

        int paquetesEnGuia = 0;
        for (Paquete p : paquetesCache) {
            if (p.getIdOperacion() == fila.operacion().getId()) {
                paquetesEnGuia++;
            }
        }
        String mensajeConfirmacion = paquetesEnGuia <= 1
                ? "Este es el último paquete de la guía " + fila.operacion().getGuia()
                        + ". Si lo eliminas, la guía quedará sin paquete.\n\n¿Deseas eliminar '"
                        + fila.paquete().getNombreProducto() + "'?"
                : "¿Deseas eliminar el paquete '" + fila.paquete().getNombreProducto()
                        + "' de la guía " + fila.operacion().getGuia() + "?";

        if (!UIHelper.confirmar("Eliminar Paquete", mensajeConfirmacion)) {
            return;
        }

        int idPaquete = fila.paquete().getId();
        boolean estabaEditandoEste = filaEditando != null
                && filaEditando.paquete() != null
                && filaEditando.paquete().getId() == idPaquete;

        botonOrigen.setDisable(true);
        principal.ejecutarEscrituraAsync(
                () -> paqueteDAO.eliminar(idPaquete),
                () -> {
                    if (estabaEditandoEste) {
                        cancelarEdicionPaquete();
                    }
                    principal.refrescarOperacionesYPaquetesAsync();
                },
                () -> botonOrigen.setDisable(false),
                "Error al eliminar paquete"
        );
    }

    private void mostrarError(String msg) {
        lblErrorPaquete.setText(msg);
        UIHelper.mostrarVisible(lblErrorPaquete, true);
    }

    private void ocultarError() {
        lblErrorPaquete.setText("");
        UIHelper.mostrarVisible(lblErrorPaquete, false);
    }
}
