package com.uniajc.controlador;

import com.uniajc.dao.TarifaDAO;
import com.uniajc.dao.TransportadoraDAO;
import com.uniajc.modelo.Tarifa;
import com.uniajc.modelo.Transportadora;
import com.uniajc.servicios.ParserPeso;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class TransportadorasTarifasController {

    @FXML private TextField txtTransNombre;
    @FXML private TextField txtTransNit;
    @FXML private TextField txtTransTelefono;
    @FXML private TextField txtTransDireccion;
    @FXML private ComboBox<String> cmbTransServicio;
    @FXML private Label lblErrorTrans;
    @FXML private TableView<Transportadora> tblTransportadoras;
    @FXML private TableColumn<Transportadora, String> colTransNombre;
    @FXML private TableColumn<Transportadora, String> colTransServicio;
    @FXML private TableColumn<Transportadora, Boolean> colTransActivo;

    @FXML private Label lblTituloTarifas;
    @FXML private TextField txtTarifaPesoMin;
    @FXML private TextField txtTarifaPesoMax;
    @FXML private TextField txtTarifaValor;
    @FXML private Label lblErrorTarifa;
    @FXML private TableView<Tarifa> tblTarifas;
    @FXML private TableColumn<Tarifa, BigDecimal> colTarPesoMin;
    @FXML private TableColumn<Tarifa, BigDecimal> colTarPesoMax;
    @FXML private TableColumn<Tarifa, BigDecimal> colTarValor;

    private final TransportadoraDAO transportadoraDAO = new TransportadoraDAO();
    private final TarifaDAO tarifaDAO = new TarifaDAO();

    private final ObservableList<Transportadora> listaTransportadoras = FXCollections.observableArrayList();
    private final ObservableList<Tarifa> listaTarifasFiltradas = FXCollections.observableArrayList();
    private List<Tarifa> todasLasTarifas = new ArrayList<>();

    private PrincipalController principal;
    private Transportadora transportadoraSeleccionada = null;
    private Tarifa tarifaEditando = null;

    public void configurar(PrincipalController principal) {
        this.principal = principal;

        cmbTransServicio.getItems().setAll(
                Transportadora.SERVICIO_ENVIO,
                Transportadora.SERVICIO_RECEPCION,
                Transportadora.SERVICIO_AMBOS
        );
        cmbTransServicio.setValue(Transportadora.SERVICIO_ENVIO);

        UIHelper.configurarTabla(tblTransportadoras);
        colTransNombre.setCellValueFactory(new PropertyValueFactory<>("nombre"));
        colTransServicio.setCellValueFactory(new PropertyValueFactory<>("tipoServicio"));
        colTransActivo.setCellValueFactory(new PropertyValueFactory<>("activo"));
        UIHelper.configurarColumnaActivo(colTransActivo);
        tblTransportadoras.setItems(listaTransportadoras);

        tblTransportadoras.getSelectionModel().selectedItemProperty().addListener((obs, oldSel, newSel) -> {
            if (newSel != null) {
                seleccionarTransportadora(newSel);
            }
        });

        UIHelper.configurarTabla(tblTarifas);
        colTarPesoMin.setCellValueFactory(new PropertyValueFactory<>("pesoMin"));
        colTarPesoMax.setCellValueFactory(new PropertyValueFactory<>("pesoMax"));
        colTarValor.setCellValueFactory(new PropertyValueFactory<>("valor"));
        UIHelper.configurarColumnaDinero(colTarValor);
        tblTarifas.setItems(listaTarifasFiltradas);

        tblTarifas.getSelectionModel().selectedItemProperty().addListener((obs, oldSel, newSel) -> {
            if (newSel != null) {
                cargarTarifaEnFormulario(newSel);
            }
        });
    }

    public void actualizarTransportadoras(List<Transportadora> transportadoras) {
        Integer idPrevio = transportadoraSeleccionada != null ? transportadoraSeleccionada.getId() : null;
        listaTransportadoras.setAll(transportadoras);

        Transportadora aSeleccionar = null;
        if (idPrevio != null) {
            for (Transportadora t : transportadoras) {
                if (t.getId() == idPrevio) {
                    aSeleccionar = t;
                    break;
                }
            }
        }
        if (aSeleccionar == null && !transportadoras.isEmpty()) {
            for (Transportadora t : transportadoras) {
                if (t.soportaEnvios()) {
                    aSeleccionar = t;
                    break;
                }
            }
            if (aSeleccionar == null) {
                aSeleccionar = transportadoras.get(0);
            }
        }

        if (aSeleccionar != null) {
            tblTransportadoras.getSelectionModel().select(aSeleccionar);
            seleccionarTransportadora(aSeleccionar);
        }
    }

    public void actualizarTarifas(List<Tarifa> tarifas) {
        this.todasLasTarifas = new ArrayList<>(tarifas);
        refrescarTarifasDeSeleccionada();
    }

    private void seleccionarTransportadora(Transportadora t) {
        transportadoraSeleccionada = t;
        txtTransNombre.setText(t.getNombre());
        txtTransNit.setText(t.getNit() != null ? t.getNit() : "");
        txtTransTelefono.setText(t.getTelefonoContacto() != null ? t.getTelefonoContacto() : "");
        txtTransDireccion.setText(t.getDireccion() != null ? t.getDireccion() : "");
        cmbTransServicio.setValue(t.getTipoServicio());
        ocultarErrorTrans();
        limpiarCamposTarifa();
        refrescarTarifasDeSeleccionada();
    }

    private void refrescarTarifasDeSeleccionada() {
        listaTarifasFiltradas.clear();
        if (transportadoraSeleccionada == null) {
            lblTituloTarifas.setText("Tarifas (1 a 50 kg)");
            return;
        }
        lblTituloTarifas.setText("Tarifas (1 a 50 kg) — " + transportadoraSeleccionada.getNombre());
        for (Tarifa tar : todasLasTarifas) {
            if (tar.getIdTransportadora() == transportadoraSeleccionada.getId()) {
                listaTarifasFiltradas.add(tar);
            }
        }
    }

    private void cargarTarifaEnFormulario(Tarifa t) {
        tarifaEditando = t;
        txtTarifaPesoMin.setText(t.getPesoMin().toPlainString());
        txtTarifaPesoMax.setText(t.getPesoMax().toPlainString());
        txtTarifaValor.setText(t.getValor().toPlainString());
        ocultarErrorTarifa();
    }

    @FXML
    private void guardarTransportadora() {
        ocultarErrorTrans();
        if (!UIHelper.esAdministradorActual()) {
            return;
        }
        String nombre = txtTransNombre.getText() != null ? txtTransNombre.getText().trim() : "";
        String nit = txtTransNit.getText() != null ? txtTransNit.getText().trim() : "";
        String tel = txtTransTelefono.getText() != null ? txtTransTelefono.getText().trim() : "";
        String dir = txtTransDireccion.getText() != null ? txtTransDireccion.getText().trim() : "";
        String servicio = cmbTransServicio.getValue();

        if (nombre.isEmpty()) {
            mostrarErrorTrans("El nombre de la transportadora es obligatorio.");
            return;
        }
        if (servicio == null || servicio.isBlank()) {
            mostrarErrorTrans("Seleccione el tipo de servicio.");
            return;
        }

        Transportadora editando = transportadoraSeleccionada;
        principal.ejecutarEscrituraAsync(() -> {
            if (editando == null) {
                Transportadora t = new Transportadora();
                t.setNombre(nombre);
                t.setNit(nit.isEmpty() ? null : nit);
                t.setTelefonoContacto(tel.isEmpty() ? null : tel);
                t.setDireccion(dir.isEmpty() ? null : dir);
                t.setTipoServicio(servicio);
                t.setActivo(true);
                transportadoraDAO.insertar(t);
            } else {
                editando.setNombre(nombre);
                editando.setNit(nit.isEmpty() ? null : nit);
                editando.setTelefonoContacto(tel.isEmpty() ? null : tel);
                editando.setDireccion(dir.isEmpty() ? null : dir);
                editando.setTipoServicio(servicio);
                transportadoraDAO.actualizar(editando);
            }
        }, principal::cargarTransportadorasAsync, "Error al guardar transportadora");
    }

    @FXML
    private void limpiarCamposTransportadora() {
        tblTransportadoras.getSelectionModel().clearSelection();
        transportadoraSeleccionada = null;
        txtTransNombre.clear();
        txtTransNit.clear();
        txtTransTelefono.clear();
        txtTransDireccion.clear();
        cmbTransServicio.setValue(Transportadora.SERVICIO_ENVIO);
        ocultarErrorTrans();
        refrescarTarifasDeSeleccionada();
    }

    @FXML
    private void cambiarEstadoTransportadora() {
        if (!UIHelper.esAdministradorActual()) {
            return;
        }
        Transportadora t = tblTransportadoras.getSelectionModel().getSelectedItem();
        if (t == null) {
            UIHelper.mostrarMensaje("Selección requerida", "Seleccione una transportadora de la tabla.");
            return;
        }
        boolean nuevoEstado = !t.isActivo();
        int id = t.getId();
        principal.ejecutarEscrituraAsync(
                () -> transportadoraDAO.cambiarEstadoActivo(id, nuevoEstado),
                principal::cargarTransportadorasAsync,
                "Error al cambiar estado de la transportadora"
        );
    }

    @FXML
    private void guardarTarifa() {
        ocultarErrorTarifa();
        if (!UIHelper.esAdministradorActual()) {
            return;
        }
        if (transportadoraSeleccionada == null) {
            mostrarErrorTarifa("Selecciona primero una transportadora en la tabla izquierda.");
            return;
        }

        BigDecimal pesoMin;
        BigDecimal pesoMax;
        BigDecimal valor;
        try {
            pesoMin = parsearDecimal(txtTarifaPesoMin.getText());
            pesoMax = parsearDecimal(txtTarifaPesoMax.getText());
            valor = parsearDecimal(txtTarifaValor.getText());
        } catch (IllegalArgumentException e) {
            mostrarErrorTarifa("Desde, hasta y valor por kg deben ser números válidos.");
            return;
        }

        if (pesoMax.compareTo(ParserPeso.PESO_MAXIMO_KG_DEFAULT) > 0) {
            mostrarErrorTarifa("El límite máximo permitido es " + ParserPeso.formatearKg(ParserPeso.PESO_MAXIMO_KG_DEFAULT) + " kg.");
            return;
        }

        Tarifa candidata = new Tarifa(
                tarifaEditando != null ? tarifaEditando.getId() : 0,
                transportadoraSeleccionada.getId(), pesoMin, pesoMax, valor);
        if (!candidata.esRangoValido()) {
            mostrarErrorTarifa("Rango inválido: desde >= 0, hasta > desde y valor >= 0.");
            return;
        }

        for (Tarifa existente : listaTarifasFiltradas) {
            if (tarifaEditando != null && existente.getId() == tarifaEditando.getId()) {
                continue;
            }
            if (candidata.seSolapaCon(existente)) {
                mostrarErrorTarifa("El rango [" + pesoMin + ", " + pesoMax + "] se solapa con otra tarifa de " + transportadoraSeleccionada.getNombre() + ".");
                return;
            }
        }

        Tarifa editando = tarifaEditando;
        int idTrans = transportadoraSeleccionada.getId();
        principal.ejecutarEscrituraAsync(() -> {
            if (editando == null) {
                tarifaDAO.insertar(candidata);
            } else {
                editando.setIdTransportadora(idTrans);
                editando.setPesoMin(pesoMin);
                editando.setPesoMax(pesoMax);
                editando.setValor(valor);
                tarifaDAO.actualizar(editando);
            }
        }, () -> {
            limpiarCamposTarifa();
            principal.cargarTarifasAsync();
        }, "Error al guardar tarifa");
    }

    @FXML
    private void limpiarCamposTarifa() {
        tblTarifas.getSelectionModel().clearSelection();
        tarifaEditando = null;
        txtTarifaPesoMin.clear();
        txtTarifaPesoMax.clear();
        txtTarifaValor.clear();
        ocultarErrorTarifa();
    }

    @FXML
    private void eliminarTarifaSeleccionada() {
        if (!UIHelper.esAdministradorActual()) {
            return;
        }
        Tarifa t = tblTarifas.getSelectionModel().getSelectedItem();
        if (t == null) {
            UIHelper.mostrarMensaje("Selección requerida", "Seleccione una tarifa de la tabla.");
            return;
        }
        if (!UIHelper.confirmar("Eliminar Tarifa", "¿Confirma eliminar la tarifa seleccionada?")) {
            return;
        }
        int id = t.getId();
        principal.ejecutarEscrituraAsync(
                () -> tarifaDAO.eliminar(id),
                () -> {
                    limpiarCamposTarifa();
                    principal.cargarTarifasAsync();
                },
                "Error al eliminar tarifa"
        );
    }

    private BigDecimal parsearDecimal(String texto) {
        if (texto == null || texto.isBlank()) {
            throw new IllegalArgumentException();
        }
        try {
            return new BigDecimal(texto.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(e);
        }
    }

    private void mostrarErrorTrans(String msg) {
        lblErrorTrans.setText(msg);
        UIHelper.mostrarVisible(lblErrorTrans, true);
    }

    private void ocultarErrorTrans() {
        lblErrorTrans.setText("");
        UIHelper.mostrarVisible(lblErrorTrans, false);
    }

    private void mostrarErrorTarifa(String msg) {
        lblErrorTarifa.setText(msg);
        UIHelper.mostrarVisible(lblErrorTarifa, true);
    }

    private void ocultarErrorTarifa() {
        lblErrorTarifa.setText("");
        UIHelper.mostrarVisible(lblErrorTarifa, false);
    }
}
