package com.uniajc.controlador;

import com.uniajc.dao.OperacionDAO;
import com.uniajc.dao.OperacionDAO.ResumenDashboard;
import com.uniajc.modelo.Operacion;
import com.uniajc.servicios.CalculadoraTarifaService;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public class DashboardController {

    @FXML private Label lblOperacionesActivas;
    @FXML private Label lblTotalPaquetes;
    @FXML private Label lblTotalTransportadoras;
    @FXML private Label lblIngresosTotales;
    @FXML private Button btnReporteExcel;

    @FXML private TextField txtBuscarGuia;
    @FXML private DatePicker dpFechaDesde;
    @FXML private DatePicker dpFechaHasta;
    @FXML private ComboBox<String> cmbFiltroTipo;
    @FXML private ComboBox<String> cmbFiltroEstado;

    @FXML private TableView<Operacion> tblOperaciones;
    @FXML private TableColumn<Operacion, String> colFecha;
    @FXML private TableColumn<Operacion, String> colGuia;
    @FXML private TableColumn<Operacion, String> colTransportadora;
    @FXML private TableColumn<Operacion, String> colTipo;
    @FXML private TableColumn<Operacion, String> colRemitente;
    @FXML private TableColumn<Operacion, String> colDestinatario;
    @FXML private TableColumn<Operacion, String> colEstado;
    @FXML private TableColumn<Operacion, BigDecimal> colCostoTotal;

    private final OperacionDAO operacionDAO = new OperacionDAO();
    private final ObservableList<Operacion> listaOperaciones = FXCollections.observableArrayList();
    private PrincipalController principal;

    public void configurar(PrincipalController principal) {
        this.principal = principal;

        UIHelper.mostrarVisible(btnReporteExcel, UIHelper.esAdministradorActual());
        UIHelper.configurarTabla(tblOperaciones);

        cmbFiltroTipo.getItems().setAll("TODOS", Operacion.ENVIO, Operacion.RECEPCION);
        cmbFiltroTipo.setValue("TODOS");

        cmbFiltroEstado.getItems().setAll("TODOS", Operacion.REGISTRADO, Operacion.ENTREGADO, Operacion.CANCELADO);
        cmbFiltroEstado.setValue("TODOS");

        colFecha.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getFecha() != null ? d.getValue().getFecha().format(UIHelper.FORMATO_FECHA) : ""));
        colGuia.setCellValueFactory(new PropertyValueFactory<>("guia"));
        colTransportadora.setCellValueFactory(d -> new SimpleStringProperty(
                principal.obtenerNombreTransportadora(d.getValue().getIdTransportadora())));
        colTipo.setCellValueFactory(new PropertyValueFactory<>("tipo"));
        colRemitente.setCellValueFactory(new PropertyValueFactory<>("remitente"));
        colDestinatario.setCellValueFactory(new PropertyValueFactory<>("destinatario"));
        colEstado.setCellValueFactory(new PropertyValueFactory<>("estado"));
        colCostoTotal.setCellValueFactory(new PropertyValueFactory<>("costo"));

        UIHelper.configurarColumnaEstadoOperacion(colEstado);
        UIHelper.configurarColumnaDinero(colCostoTotal);
        tblOperaciones.setItems(listaOperaciones);
    }

    public void actualizarResumenKPI(ResumenDashboard resumen) {
        if (resumen == null) {
            return;
        }
        lblOperacionesActivas.setText(String.valueOf(resumen.operacionesActivas()));
        lblTotalPaquetes.setText(String.valueOf(resumen.totalPaquetes()));
        lblTotalTransportadoras.setText(resumen.transportadorasActivas() + " Activas");
        lblIngresosTotales.setText(CalculadoraTarifaService.formatearDinero(resumen.ingresosTotales()));
    }

    public void actualizarOperaciones(List<Operacion> operaciones) {
        if (!hayFiltrosActivos()) {
            listaOperaciones.setAll(operaciones);
        } else {
            aplicarFiltros();
        }
    }

    public void refrescarTabla() {
        tblOperaciones.refresh();
    }

    private boolean hayFiltrosActivos() {
        String texto = txtBuscarGuia.getText() != null ? txtBuscarGuia.getText().trim() : "";
        return !texto.isEmpty()
                || dpFechaDesde.getValue() != null
                || dpFechaHasta.getValue() != null
                || !"TODOS".equals(cmbFiltroTipo.getValue())
                || !"TODOS".equals(cmbFiltroEstado.getValue());
    }

    @FXML
    private void actualizarTodo() {
        principal.cargarDatosDesdeDAO();
    }

    @FXML
    private void irANuevaRecepcion() {
        principal.mostrarVistaRecepcion();
    }

    @FXML
    private void irANuevoEnvio() {
        principal.mostrarVistaEnvios();
    }

    @FXML
    private void abrirReporteExcel() {
        UIHelper.mostrarDialogoExportacionExcel(principal::actualizarMensajeBarra);
    }

    @FXML
    private void aplicarFiltros() {
        String guia = txtBuscarGuia.getText();
        LocalDate desde = dpFechaDesde.getValue();
        LocalDate hasta = dpFechaHasta.getValue();
        String tipo = cmbFiltroTipo.getValue();
        String estado = cmbFiltroEstado.getValue();

        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            UIHelper.mostrarError("Rango inválido", "La fecha inicial no puede ser posterior a la fecha final.");
            return;
        }

        principal.iniciarIndicadorCarga();
        Task<List<Operacion>> task = new Task<>() {
            @Override
            protected List<Operacion> call() {
                return operacionDAO.buscarPorFiltro(guia, desde, hasta, tipo, estado);
            }
        };
        task.setOnSucceeded(e -> {
            listaOperaciones.setAll(task.getValue());
            principal.finalizarIndicadorCarga(null);
        });
        task.setOnFailed(e -> {
            principal.finalizarIndicadorCarga(null);
            UIHelper.mostrarError("Error al filtrar", "No se pudieron consultar las operaciones.");
        });
        UIHelper.executor().submit(task);
    }

    @FXML
    private void limpiarFiltros() {
        txtBuscarGuia.clear();
        dpFechaDesde.setValue(null);
        dpFechaHasta.setValue(null);
        cmbFiltroTipo.setValue("TODOS");
        cmbFiltroEstado.setValue("TODOS");
        listaOperaciones.setAll(principal.getOperacionesCache());
    }

    @FXML
    private void entregarSeleccionada() {
        Operacion op = tblOperaciones.getSelectionModel().getSelectedItem();
        if (op == null) {
            UIHelper.mostrarMensaje("Selección requerida", "Seleccione una operación de la tabla.");
            return;
        }
        if (!op.puedeCambiarEstado()) {
            UIHelper.mostrarError("Operación cerrada", "Solo se pueden entregar operaciones en estado REGISTRADO.");
            return;
        }

        Optional<UIHelper.DatosEntrega> datos = UIHelper.solicitarDatosEntrega(op);
        if (datos.isEmpty()) {
            return;
        }
        UIHelper.DatosEntrega entrega = datos.get();
        int idUsuario = UIHelper.obtenerIdUsuarioActual();
        int idOp = op.getId();

        principal.ejecutarEscrituraAsync(
                () -> {
                    boolean ok = operacionDAO.registrarEntrega(idOp, entrega.nombreReceptor(), entrega.documentoReceptor(), idUsuario);
                    if (!ok) {
                        throw new IllegalStateException("No se pudo registrar la entrega (la operación ya cambió de estado).");
                    }
                },
                principal::cargarOperacionesAsync,
                "Error al confirmar entrega"
        );
    }

    @FXML
    private void cancelarSeleccionada() {
        Operacion op = tblOperaciones.getSelectionModel().getSelectedItem();
        if (op == null) {
            UIHelper.mostrarMensaje("Selección requerida", "Seleccione una operación de la tabla.");
            return;
        }
        if (!op.puedeCambiarEstado()) {
            UIHelper.mostrarError("Operación cerrada", "Solo se pueden cancelar operaciones en estado REGISTRADO.");
            return;
        }
        if (!UIHelper.confirmar("Cancelar Operación", "¿Confirma cancelar la guía " + op.getGuia() + "? Esta acción no se puede deshacer.")) {
            return;
        }

        int idOp = op.getId();
        principal.ejecutarEscrituraAsync(
                () -> {
                    boolean ok = operacionDAO.cancelar(idOp);
                    if (!ok) {
                        throw new IllegalStateException("No se pudo cancelar la operación.");
                    }
                },
                principal::cargarOperacionesAsync,
                "Error al cancelar operación"
        );
    }
}
