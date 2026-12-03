package com.uniajc.controlador;

import com.uniajc.dao.PaqueteDAO;
import com.uniajc.modelo.Operacion;
import com.uniajc.modelo.Paquete;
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

import java.util.List;

public class PaquetesController {

    @FXML private ComboBox<String> cmbPaqueteOperacion;
    @FXML private TextField txtPaqueteProducto;
    @FXML private TextField txtPaqueteCantidad;
    @FXML private TextField txtPaqueteDescripcion;
    @FXML private Label lblErrorPaquete;
    @FXML private Button btnEditarPaquete;
    @FXML private Button btnEliminarPaquete;

    @FXML private TableView<Paquete> tblPaquetes;
    @FXML private TableColumn<Paquete, Integer> colPaqId;
    @FXML private TableColumn<Paquete, String> colPaqGuia;
    @FXML private TableColumn<Paquete, String> colPaqProducto;
    @FXML private TableColumn<Paquete, String> colPaqDescripcion;
    @FXML private TableColumn<Paquete, Integer> colPaqCantidad;

    private final PaqueteDAO paqueteDAO = new PaqueteDAO();
    private final ObservableList<Paquete> listaPaquetes = FXCollections.observableArrayList();
    private PrincipalController principal;
    private Paquete paqueteEditando = null;

    public void configurar(PrincipalController principal) {
        this.principal = principal;

        boolean esAdmin = UIHelper.esAdministradorActual();
        UIHelper.mostrarVisible(btnEditarPaquete, esAdmin);
        UIHelper.mostrarVisible(btnEliminarPaquete, esAdmin);
        UIHelper.configurarTabla(tblPaquetes);

        colPaqId.setCellValueFactory(new PropertyValueFactory<>("id"));
        colPaqGuia.setCellValueFactory(d -> new SimpleStringProperty(
                principal.obtenerGuiaPorIdOperacion(d.getValue().getIdOperacion())));
        colPaqProducto.setCellValueFactory(new PropertyValueFactory<>("nombreProducto"));
        colPaqDescripcion.setCellValueFactory(new PropertyValueFactory<>("descripcion"));
        colPaqCantidad.setCellValueFactory(new PropertyValueFactory<>("cantidad"));
        tblPaquetes.setItems(listaPaquetes);
    }

    public void actualizarOperaciones(List<Operacion> operaciones) {
        String seleccionada = cmbPaqueteOperacion.getValue();
        cmbPaqueteOperacion.getItems().clear();
        for (Operacion op : operaciones) {
            cmbPaqueteOperacion.getItems().add(op.toString());
        }
        if (seleccionada != null && cmbPaqueteOperacion.getItems().contains(seleccionada)) {
            cmbPaqueteOperacion.setValue(seleccionada);
        }
        tblPaquetes.refresh();
    }

    public void actualizarPaquetes(List<Paquete> paquetes) {
        listaPaquetes.setAll(paquetes);
    }

    @FXML
    private void guardarPaquete() {
        ocultarError();
        if (paqueteEditando != null && !UIHelper.esAdministradorActual()) {
            mostrarError("Solo el Administrador puede editar paquetes ya registrados.");
            return;
        }

        Operacion op = buscarOperacionPorTexto(cmbPaqueteOperacion.getValue());
        String producto = txtPaqueteProducto.getText() != null ? txtPaqueteProducto.getText().trim() : "";
        String desc = txtPaqueteDescripcion.getText() != null ? txtPaqueteDescripcion.getText().trim() : "";
        String strCant = txtPaqueteCantidad.getText() != null ? txtPaqueteCantidad.getText().trim() : "";

        if (paqueteEditando == null && op == null) {
            mostrarError("Seleccione una guía u operación.");
            return;
        }
        if (producto.isEmpty()) {
            mostrarError("El nombre del producto es obligatorio.");
            return;
        }
        int cantidad;
        try {
            cantidad = Integer.parseInt(strCant);
            if (cantidad <= 0) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException e) {
            mostrarError("La cantidad debe ser un número entero mayor que 0.");
            return;
        }

        Paquete editando = paqueteEditando;
        principal.ejecutarEscrituraAsync(() -> {
            if (editando == null) {
                Paquete p = new Paquete();
                p.setIdOperacion(op.getId());
                p.setNombreProducto(producto);
                p.setCantidad(cantidad);
                p.setDescripcion(desc.isEmpty() ? null : desc);
                paqueteDAO.insertar(p);
            } else {
                if (op != null) {
                    editando.setIdOperacion(op.getId());
                }
                editando.setNombreProducto(producto);
                editando.setCantidad(cantidad);
                editando.setDescripcion(desc.isEmpty() ? null : desc);
                paqueteDAO.actualizar(editando);
            }
        }, () -> {
            limpiarCamposPaquete();
            principal.cargarPaquetesAsync();
        }, "Error al guardar paquete");
    }

    @FXML
    private void cargarPaqueteSeleccionado() {
        if (!UIHelper.esAdministradorActual()) {
            UIHelper.mostrarError("Acceso denegado", "Solo el Administrador puede editar paquetes.");
            return;
        }
        Paquete p = tblPaquetes.getSelectionModel().getSelectedItem();
        if (p == null) {
            UIHelper.mostrarMensaje("Selección requerida", "Seleccione un paquete de la tabla.");
            return;
        }
        paqueteEditando = p;
        txtPaqueteProducto.setText(p.getNombreProducto());
        txtPaqueteCantidad.setText(String.valueOf(p.getCantidad()));
        txtPaqueteDescripcion.setText(p.getDescripcion() != null ? p.getDescripcion() : "");
        cmbPaqueteOperacion.setValue(principal.obtenerGuiaPorIdOperacion(p.getIdOperacion()));
    }

    @FXML
    private void limpiarCamposPaquete() {
        paqueteEditando = null;
        txtPaqueteProducto.clear();
        txtPaqueteCantidad.setText("1");
        txtPaqueteDescripcion.clear();
        ocultarError();
    }

    @FXML
    private void filtrarPaquetesPorGuia() {
        Operacion op = buscarOperacionPorTexto(cmbPaqueteOperacion.getValue());
        if (op == null) {
            UIHelper.mostrarMensaje("Seleccione una guía", "Elija primero una guía en el desplegable superior.");
            return;
        }
        int idOp = op.getId();
        principal.iniciarIndicadorCarga();
        Task<List<Paquete>> task = new Task<>() {
            @Override
            protected List<Paquete> call() {
                return paqueteDAO.listarPorOperacion(idOp);
            }
        };
        task.setOnSucceeded(e -> {
            listaPaquetes.setAll(task.getValue());
            principal.finalizarIndicadorCarga(null);
        });
        task.setOnFailed(e -> principal.finalizarIndicadorCarga(null));
        UIHelper.executor().submit(task);
    }

    @FXML
    private void verTodosLosPaquetes() {
        principal.cargarPaquetesAsync();
    }

    @FXML
    private void eliminarPaqueteSeleccionado() {
        if (!UIHelper.esAdministradorActual()) {
            UIHelper.mostrarError("Acceso denegado", "Solo el Administrador puede eliminar paquetes.");
            return;
        }
        Paquete p = tblPaquetes.getSelectionModel().getSelectedItem();
        if (p == null) {
            UIHelper.mostrarMensaje("Selección requerida", "Seleccione un paquete de la tabla.");
            return;
        }
        if (!UIHelper.confirmar("Eliminar Paquete", "¿Desea eliminar el paquete '" + p.getNombreProducto() + "'?")) {
            return;
        }
        int id = p.getId();
        principal.ejecutarEscrituraAsync(
                () -> paqueteDAO.eliminar(id),
                principal::cargarPaquetesAsync,
                "Error al eliminar paquete"
        );
    }

    private Operacion buscarOperacionPorTexto(String texto) {
        if (texto == null) {
            return null;
        }
        for (Operacion op : principal.getOperacionesCache()) {
            if (texto.equals(op.toString())) {
                return op;
            }
        }
        return null;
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
