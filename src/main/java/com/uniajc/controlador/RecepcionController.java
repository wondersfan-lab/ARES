package com.uniajc.controlador;

import com.uniajc.dao.OperacionDAO;
import com.uniajc.modelo.Operacion;
import com.uniajc.modelo.Transportadora;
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
import javafx.scene.control.cell.PropertyValueFactory;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class RecepcionController {

    @FXML private ComboBox<String> cmbRecepcionTransportadora;
    @FXML private TextField txtRecepcionGuia;
    @FXML private TextField txtRecepcionRemitente;
    @FXML private TextField txtRecepcionDestinatario;
    @FXML private TextField txtRecepcionTelefonoDest;
    @FXML private TextField txtRecepcionObservaciones;
    @FXML private Label lblErrorRecepcion;
    @FXML private Button btnExcelRecepcion;
    @FXML private Button btnEditarRecepcion;

    @FXML private TextField txtBuscarRecepcion;
    @FXML private DatePicker dpRecepcionDesde;
    @FXML private DatePicker dpRecepcionHasta;

    @FXML private TableView<Operacion> tblRecepciones;
    @FXML private TableColumn<Operacion, String> colRecFecha;
    @FXML private TableColumn<Operacion, String> colRecGuia;
    @FXML private TableColumn<Operacion, String> colRecTransportadora;
    @FXML private TableColumn<Operacion, String> colRecDestinatario;
    @FXML private TableColumn<Operacion, String> colRecTelefono;
    @FXML private TableColumn<Operacion, String> colRecReceptor;
    @FXML private TableColumn<Operacion, String> colRecEstado;

    private final OperacionDAO operacionDAO = new OperacionDAO();
    private final ObservableList<Operacion> listaRecepciones = FXCollections.observableArrayList();
    private PrincipalController principal;
    private Operacion recepcionEditando = null;

    public void configurar(PrincipalController principal) {
        this.principal = principal;

        boolean esAdmin = UIHelper.esAdministradorActual();
        UIHelper.mostrarVisible(btnExcelRecepcion, esAdmin);
        UIHelper.mostrarVisible(btnEditarRecepcion, esAdmin);
        UIHelper.configurarTabla(tblRecepciones);

        colRecFecha.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getFecha() != null ? d.getValue().getFecha().format(UIHelper.FORMATO_FECHA) : ""));
        colRecGuia.setCellValueFactory(new PropertyValueFactory<>("guia"));
        colRecTransportadora.setCellValueFactory(d -> new SimpleStringProperty(
                principal.obtenerNombreTransportadora(d.getValue().getIdTransportadora())));
        colRecDestinatario.setCellValueFactory(new PropertyValueFactory<>("destinatario"));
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
        }
        tblRecepciones.refresh();
    }

    public void actualizarOperaciones(List<Operacion> todas) {
        if (!hayFiltrosActivos()) {
            List<Operacion> recepciones = new ArrayList<>();
            for (Operacion op : todas) {
                if (op.esRecepcion()) {
                    recepciones.add(op);
                }
            }
            listaRecepciones.setAll(recepciones);
        } else {
            filtrarRecepciones();
        }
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
        if (recepcionEditando != null && !UIHelper.esAdministradorActual()) {
            mostrarError("Solo el Administrador puede editar recepciones ya registradas.");
            return;
        }

        Transportadora t = principal.buscarTransportadoraPorNombre(cmbRecepcionTransportadora.getValue());
        if (t == null) {
            mostrarError("Seleccione una transportadora.");
            return;
        }

        String guia = txtRecepcionGuia.getText() != null ? txtRecepcionGuia.getText().trim() : "";
        String remitente = txtRecepcionRemitente.getText() != null ? txtRecepcionRemitente.getText().trim() : "";
        String destinatario = txtRecepcionDestinatario.getText() != null ? txtRecepcionDestinatario.getText().trim() : "";
        String telefono = txtRecepcionTelefonoDest.getText() != null ? txtRecepcionTelefonoDest.getText().trim() : "";
        String obs = txtRecepcionObservaciones.getText() != null ? txtRecepcionObservaciones.getText().trim() : "";

        if (guia.isEmpty()) {
            mostrarError("El número de guía es obligatorio.");
            return;
        }
        if (!esGuiaUnicaRecepcion(t.getId(), guia)) {
            mostrarError("Ya existe una recepción con esa guía para esta transportadora.");
            return;
        }
        if (remitente.isEmpty() || destinatario.isEmpty()) {
            mostrarError("Remitente y destinatario son obligatorios.");
            return;
        }
        if (!telefono.isEmpty() && !telefono.matches("[0-9+\\-\\s]{7,20}")) {
            mostrarError("Teléfono inválido (use 7 a 20 dígitos).");
            return;
        }

        int idUsuario = UIHelper.obtenerIdUsuarioActual();
        Operacion editando = recepcionEditando;

        principal.ejecutarEscrituraAsync(() -> {
            if (editando == null) {
                Operacion op = new Operacion();
                op.setIdTransportadora(t.getId());
                op.setIdUsuario(idUsuario);
                op.setTipo(Operacion.RECEPCION);
                op.setGuia(guia);
                op.setRemitente(remitente);
                op.setDestinatario(destinatario);
                op.setTelefonoDestinatario(telefono.isEmpty() ? null : telefono);
                op.setObservaciones(obs.isEmpty() ? null : obs);
                operacionDAO.insertar(op);
            } else {
                editando.setIdTransportadora(t.getId());
                editando.setGuia(guia);
                editando.setRemitente(remitente);
                editando.setDestinatario(destinatario);
                editando.setTelefonoDestinatario(telefono.isEmpty() ? null : telefono);
                editando.setObservaciones(obs.isEmpty() ? null : obs);
                operacionDAO.actualizar(editando);
            }
        }, () -> {
            limpiarCamposRecepcion();
            principal.cargarOperacionesAsync();
        }, "Error al guardar recepción");
    }

    @FXML
    private void cargarRecepcionSeleccionada() {
        if (!UIHelper.esAdministradorActual()) {
            UIHelper.mostrarError("Acceso denegado", "Solo el Administrador puede editar recepciones.");
            return;
        }
        Operacion op = tblRecepciones.getSelectionModel().getSelectedItem();
        if (op == null) {
            UIHelper.mostrarMensaje("Selección requerida", "Seleccione una recepción de la tabla.");
            return;
        }
        recepcionEditando = op;
        cmbRecepcionTransportadora.setValue(principal.obtenerNombreTransportadora(op.getIdTransportadora()));
        txtRecepcionGuia.setText(op.getGuia());
        txtRecepcionRemitente.setText(op.getRemitente());
        txtRecepcionDestinatario.setText(op.getDestinatario());
        txtRecepcionTelefonoDest.setText(op.getTelefonoDestinatario() != null ? op.getTelefonoDestinatario() : "");
        txtRecepcionObservaciones.setText(op.getObservaciones() != null ? op.getObservaciones() : "");
    }

    @FXML
    private void limpiarCamposRecepcion() {
        recepcionEditando = null;
        txtRecepcionGuia.clear();
        txtRecepcionRemitente.clear();
        txtRecepcionDestinatario.clear();
        txtRecepcionTelefonoDest.clear();
        txtRecepcionObservaciones.clear();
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

        principal.ejecutarEscrituraAsync(
                () -> {
                    if (!operacionDAO.registrarEntrega(idOp, entrega.nombreReceptor(), entrega.documentoReceptor(), idUsuario)) {
                        throw new IllegalStateException("No se pudo confirmar la entrega.");
                    }
                },
                principal::cargarOperacionesAsync,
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
        principal.ejecutarEscrituraAsync(
                () -> {
                    if (!operacionDAO.cancelar(idOp)) {
                        throw new IllegalStateException("No se pudo cancelar la recepción.");
                    }
                },
                principal::cargarOperacionesAsync,
                "Error al cancelar recepción"
        );
    }

    @FXML
    private void abrirReporteExcel() {
        UIHelper.mostrarDialogoExportacionExcel(principal::actualizarMensajeBarra);
    }

    private boolean hayFiltrosActivos() {
        String txt = txtBuscarRecepcion.getText() != null ? txtBuscarRecepcion.getText().trim() : "";
        return !txt.isEmpty() || dpRecepcionDesde.getValue() != null || dpRecepcionHasta.getValue() != null;
    }

    @FXML
    private void filtrarRecepciones() {
        String guia = txtBuscarRecepcion.getText();
        LocalDate desde = dpRecepcionDesde.getValue();
        LocalDate hasta = dpRecepcionHasta.getValue();
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            UIHelper.mostrarError("Rango inválido", "La fecha inicial no puede ser posterior a la fecha final.");
            return;
        }
        principal.iniciarIndicadorCarga();
        Task<List<Operacion>> task = new Task<>() {
            @Override
            protected List<Operacion> call() {
                return operacionDAO.buscarPorFiltro(guia, desde, hasta, Operacion.RECEPCION, null);
            }
        };
        task.setOnSucceeded(e -> {
            listaRecepciones.setAll(task.getValue());
            principal.finalizarIndicadorCarga(null);
        });
        task.setOnFailed(e -> principal.finalizarIndicadorCarga(null));
        UIHelper.executor().submit(task);
    }

    @FXML
    private void limpiarFiltroRecepciones() {
        txtBuscarRecepcion.clear();
        dpRecepcionDesde.setValue(null);
        dpRecepcionHasta.setValue(null);
        actualizarOperaciones(principal.getOperacionesCache());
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
