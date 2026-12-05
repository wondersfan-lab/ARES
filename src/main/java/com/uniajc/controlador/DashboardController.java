package com.uniajc.controlador;

import com.uniajc.dao.OperacionDAO;
import com.uniajc.dao.OperacionDAO.ResumenDashboard;
import com.uniajc.modelo.Operacion;
import com.uniajc.modelo.Transportadora;
import com.uniajc.servicios.CalculadoraTarifaService;
import com.uniajc.servicios.ExportadorExcel;
import com.uniajc.servicios.ExportadorExcel.ResultadoExportacion;
import com.uniajc.servicios.GuiaService;
import com.uniajc.servicios.PaqueteService;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;

import java.io.IOException;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

public class DashboardController {

    private static final String TODAS = "TODAS";

    @FXML private Label lblOperacionesActivas;
    @FXML private Label lblTotalPaquetes;
    @FXML private Label lblTotalTransportadoras;
    @FXML private Label lblIngresosTotales;
    @FXML private Button btnReporteExcel;
    @FXML private Button btnConfirmarEntrega;
    @FXML private Button btnCancelarOperacion;

    @FXML private TextField txtBuscarGuia;
    @FXML private ComboBox<String> cmbFiltroTransportadora;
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
    private final AtomicBoolean exportandoExcel = new AtomicBoolean(false);
    private List<Operacion> operacionesBase = Collections.emptyList();
    private boolean actualizandoFiltros = false;
    private PrincipalController principal;

    public void configurar(PrincipalController principal) {
        this.principal = principal;

        UIHelper.configurarTabla(tblOperaciones);

        cmbFiltroTransportadora.getItems().setAll(TODAS);
        cmbFiltroTransportadora.setValue(TODAS);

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

        txtBuscarGuia.textProperty().addListener((obs, oldVal, newVal) -> {
            if (!actualizandoFiltros) {
                aplicarFiltrosEnMemoria();
            }
        });
        cmbFiltroTransportadora.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (!actualizandoFiltros) {
                aplicarFiltrosEnMemoria();
            }
        });
        cmbFiltroTipo.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (!actualizandoFiltros) {
                aplicarFiltrosEnMemoria();
            }
        });
        cmbFiltroEstado.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (!actualizandoFiltros) {
                aplicarFiltrosEnMemoria();
            }
        });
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
        operacionesBase = (operaciones != null) ? List.copyOf(operaciones) : Collections.emptyList();
        aplicarFiltrosEnMemoria();
    }

    public void actualizarTransportadoras(List<Transportadora> transportadoras) {
        String previa = cmbFiltroTransportadora.getValue();
        List<String> items = new ArrayList<>();
        items.add(TODAS);
        if (transportadoras != null) {
            for (Transportadora t : transportadoras) {
                if (t != null && t.getNombre() != null && !t.getNombre().isBlank()) {
                    items.add(t.getNombre());
                }
            }
        }
        actualizandoFiltros = true;
        try {
            cmbFiltroTransportadora.getItems().setAll(items);
            if (previa != null && items.contains(previa)) {
                cmbFiltroTransportadora.setValue(previa);
            } else {
                cmbFiltroTransportadora.setValue(TODAS);
            }
        } finally {
            actualizandoFiltros = false;
        }
        tblOperaciones.refresh();
        aplicarFiltrosEnMemoria();
    }

    public void refrescarTabla() {
        tblOperaciones.refresh();
    }

    private void aplicarFiltrosEnMemoria() {
        Operacion seleccionada = tblOperaciones.getSelectionModel().getSelectedItem();
        Integer idSeleccionado = seleccionada != null ? seleccionada.getId() : null;

        String texto = normalizarTexto(txtBuscarGuia.getText());
        String transportadora = cmbFiltroTransportadora.getValue();
        String tipo = cmbFiltroTipo.getValue();
        String estado = cmbFiltroEstado.getValue();

        List<Operacion> filtradas = new ArrayList<>();
        for (Operacion op : operacionesBase) {
            if (transportadora != null && !TODAS.equals(transportadora)) {
                String nomTrans = principal.obtenerNombreTransportadora(op.getIdTransportadora());
                if (!transportadora.equals(nomTrans)) {
                    continue;
                }
            }
            if (tipo != null && !"TODOS".equals(tipo) && !tipo.equals(op.getTipo())) {
                continue;
            }
            if (estado != null && !"TODOS".equals(estado) && !estado.equals(op.getEstado())) {
                continue;
            }
            if (!texto.isEmpty() && !coincideBusqueda(op, texto)) {
                continue;
            }
            filtradas.add(op);
        }

        listaOperaciones.setAll(filtradas);
        if (idSeleccionado != null) {
            for (Operacion op : listaOperaciones) {
                if (op.getId() == idSeleccionado) {
                    tblOperaciones.getSelectionModel().select(op);
                    break;
                }
            }
        }
    }

    private boolean coincideBusqueda(Operacion op, String textoNormalizado) {
        String remitente = normalizarTexto(op.getRemitente());
        String destinatario = normalizarTexto(op.getDestinatario());
        String cedula = PaqueteService.normalizarCedula(op.getDocumentoDestinatario());
        String busqCed = PaqueteService.normalizarCedula(txtBuscarGuia.getText());
        return GuiaService.coincideGuia(op.getGuia(), txtBuscarGuia.getText())
                || remitente.contains(textoNormalizado)
                || destinatario.contains(textoNormalizado)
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
    private void actualizarTodo() {
        principal.cargarDatosDesdeDAO();
    }

    @FXML
    private void abrirReporteExcel() {
        if (!exportandoExcel.compareAndSet(false, true)) {
            return;
        }
        String textoOriginal = btnReporteExcel.getText();
        btnReporteExcel.setDisable(true);
        btnReporteExcel.setText(" Actualizando...");
        principal.iniciarIndicadorCarga();

        Task<ResultadoExportacion> task = new Task<>() {
            @Override
            protected ResultadoExportacion call() throws Exception {
                return ExportadorExcel.exportarDesdeBaseDeDatos();
            }
        };
        task.setOnSucceeded(e -> {
            btnReporteExcel.setDisable(false);
            btnReporteExcel.setText(textoOriginal);
            exportandoExcel.set(false);
            ResultadoExportacion res = task.getValue();
            principal.finalizarIndicadorCarga("Excel actualizado: " + res.getTotalRegistros() + " registros");
            UIHelper.mostrarExitoExcelConAbrir(res);
        });
        task.setOnFailed(e -> {
            btnReporteExcel.setDisable(false);
            btnReporteExcel.setText(textoOriginal);
            exportandoExcel.set(false);
            principal.finalizarIndicadorCarga(null);
            Throwable ex = task.getException();
            String mensaje;
            if (ex instanceof IOException) {
                mensaje = "Cierra el archivo de Excel e inténtalo de nuevo";
            } else if (ex != null && ex.getMessage() != null && !ex.getMessage().isBlank()) {
                mensaje = ex.getMessage();
            } else {
                mensaje = "No se pudo actualizar el archivo de Excel. Verifica la conexión con la base de datos.";
            }
            UIHelper.mostrarError("Error al actualizar Excel", mensaje);
        });
        UIHelper.executor().submit(task);
    }

    @FXML
    private void limpiarFiltros() {
        actualizandoFiltros = true;
        try {
            txtBuscarGuia.clear();
            cmbFiltroTransportadora.setValue(TODAS);
            cmbFiltroTipo.setValue("TODOS");
            cmbFiltroEstado.setValue("TODOS");
        } finally {
            actualizandoFiltros = false;
        }
        aplicarFiltrosEnMemoria();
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

        btnConfirmarEntrega.setDisable(true);
        principal.ejecutarEscrituraAsync(
                () -> {
                    boolean ok = operacionDAO.registrarEntregaConObservacion(
                            idOp, entrega.nombreReceptor(), entrega.documentoReceptor(),
                            idUsuario, entrega.notaVerificacion());
                    if (!ok) {
                        throw new IllegalStateException("No se pudo registrar la entrega (la operación ya cambió de estado).");
                    }
                },
                principal::cargarOperacionesAsync,
                () -> btnConfirmarEntrega.setDisable(false),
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
        btnCancelarOperacion.setDisable(true);
        principal.ejecutarEscrituraAsync(
                () -> {
                    boolean ok = operacionDAO.cancelar(idOp);
                    if (!ok) {
                        throw new IllegalStateException("No se pudo cancelar la operación.");
                    }
                },
                principal::cargarOperacionesAsync,
                () -> btnCancelarOperacion.setDisable(false),
                "Error al cancelar operación"
        );
    }
}
