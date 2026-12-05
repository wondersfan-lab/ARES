package com.uniajc.controlador;

import com.uniajc.dao.OperacionDAO;
import com.uniajc.dao.TarifaDAO;
import com.uniajc.dao.TransportadoraDAO;
import com.uniajc.modelo.Operacion;
import com.uniajc.modelo.Tarifa;
import com.uniajc.modelo.Transportadora;
import com.uniajc.servicios.GuiaService;
import com.uniajc.servicios.PaqueteService;
import com.uniajc.servicios.ParserPeso;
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

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class TransportadorasTarifasController {

    @FXML private TextField txtTransNombre;
    @FXML private TextField txtTransPrefijo;
    @FXML private TextField txtTransNit;
    @FXML private TextField txtTransTelefono;
    @FXML private TextField txtTransDireccion;
    @FXML private ComboBox<String> cmbTransServicio;
    @FXML private Button btnGuardarTrans;
    @FXML private Button btnCambiarEstadoTrans;
    @FXML private Label lblErrorTrans;
    @FXML private TableView<Transportadora> tblTransportadoras;
    @FXML private TableColumn<Transportadora, String> colTransNombre;
    @FXML private TableColumn<Transportadora, String> colTransPrefijo;
    @FXML private TableColumn<Transportadora, String> colTransServicio;
    @FXML private TableColumn<Transportadora, Boolean> colTransActivo;

    @FXML private Label lblTituloTarifas;
    @FXML private TextField txtTarifaPesoMin;
    @FXML private TextField txtTarifaPesoMax;
    @FXML private TextField txtTarifaValor;
    @FXML private Button btnGuardarTarifa;
    @FXML private Button btnEliminarTarifa;
    @FXML private Label lblErrorTarifa;
    @FXML private TableView<Tarifa> tblTarifas;
    @FXML private TableColumn<Tarifa, BigDecimal> colTarPesoMin;
    @FXML private TableColumn<Tarifa, BigDecimal> colTarPesoMax;
    @FXML private TableColumn<Tarifa, BigDecimal> colTarValor;

    private final TransportadoraDAO transportadoraDAO = new TransportadoraDAO();
    private final TarifaDAO tarifaDAO = new TarifaDAO();
    private final OperacionDAO operacionDAO = new OperacionDAO();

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
                Transportadora.SERVICIO_RECEPCION
        );
        cmbTransServicio.setValue(Transportadora.SERVICIO_ENVIO);

        UIHelper.configurarTabla(tblTransportadoras);
        colTransNombre.setCellValueFactory(new PropertyValueFactory<>("nombre"));
        colTransPrefijo.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().obtenerPrefijoEfectivo()));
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
        txtTransPrefijo.setText(t.obtenerPrefijoEfectivo());
        txtTransNit.setText(t.getNit() != null ? t.getNit() : "");
        txtTransTelefono.setText(t.getTelefonoContacto() != null ? t.getTelefonoContacto() : "");
        txtTransDireccion.setText(t.getDireccion() != null ? t.getDireccion() : "");
        if (t.getTipoServicio() != null && !cmbTransServicio.getItems().contains(t.getTipoServicio())) {
            cmbTransServicio.getItems().add(t.getTipoServicio());
        }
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
        if (Transportadora.SERVICIO_RECEPCION.equals(transportadoraSeleccionada.getTipoServicio())) {
            lblTituloTarifas.setText("Tarifas — " + transportadoraSeleccionada.getNombre() + " (Solo Recepción: no aplica)");
        } else {
            lblTituloTarifas.setText("Tarifas (1 a 50 kg) — " + transportadoraSeleccionada.getNombre());
        }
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
        String dir = txtTransDireccion.getText() != null ? txtTransDireccion.getText().trim() : "";
        String servicio = cmbTransServicio.getValue();

        if (nombre.isEmpty()) {
            mostrarErrorTrans("El nombre de la transportadora es obligatorio.");
            return;
        }
        if (nombre.length() > 100) {
            mostrarErrorTrans("El nombre no puede superar los 100 caracteres.");
            return;
        }
        String nit;
        try {
            nit = PaqueteService.validarNitColombianoOpcional(txtTransNit.getText());
        } catch (IllegalArgumentException ex) {
            mostrarErrorTrans(ex.getMessage());
            return;
        }
        String tel;
        try {
            tel = PaqueteService.validarTelefonoOpcional(txtTransTelefono.getText());
        } catch (IllegalArgumentException ex) {
            mostrarErrorTrans(ex.getMessage());
            return;
        }
        if (dir.length() > 150) {
            mostrarErrorTrans("La dirección no puede superar los 150 caracteres.");
            return;
        }
        String prefijo;
        try {
            prefijo = GuiaService.validarPrefijo(txtTransPrefijo.getText());
        } catch (IllegalArgumentException ex) {
            mostrarErrorTrans(ex.getMessage());
            return;
        }
        for (Transportadora otra : listaTransportadoras) {
            if (transportadoraSeleccionada != null && otra.getId() == transportadoraSeleccionada.getId()) {
                continue;
            }
            if (nombre.equalsIgnoreCase(otra.getNombre())) {
                mostrarErrorTrans("Ya existe una transportadora registrada con el nombre " + otra.getNombre() + ".");
                return;
            }
            if (prefijo.equalsIgnoreCase(otra.obtenerPrefijoEfectivo())) {
                mostrarErrorTrans("El prefijo " + prefijo + " ya está asignado a " + otra.getNombre() + ".");
                return;
            }
            if (nit != null && otra.getNit() != null && nit.equalsIgnoreCase(otra.getNit().trim())) {
                mostrarErrorTrans("El NIT " + nit + " ya está asignado a " + otra.getNombre() + ".");
                return;
            }
        }
        if (servicio == null || servicio.isBlank()) {
            mostrarErrorTrans("Seleccione el tipo de servicio.");
            return;
        }

        Transportadora editando = transportadoraSeleccionada;
        if (editando != null && !servicio.equals(editando.getTipoServicio())) {
            String errorServicio = validarCambioServicioEnCache(editando, servicio);
            if (errorServicio != null) {
                mostrarErrorTrans(errorServicio);
                return;
            }
        }
        if (editando != null && !prefijo.equalsIgnoreCase(editando.obtenerPrefijoEfectivo())) {
            boolean ok = UIHelper.confirmar(
                    "Cambio de prefijo de guía",
                    "Cambiar el prefijo de " + editando.obtenerPrefijoEfectivo() + " a " + prefijo
                            + " aplicará solo a nuevas operaciones y NO alterará las guías ya registradas. ¿Desea continuar?"
            );
            if (!ok) {
                return;
            }
        }

        String nitFinal = nit;
        String telFinal = tel;
        btnGuardarTrans.setDisable(true);
        principal.ejecutarEscrituraAsync(() -> {
            if (editando == null) {
                Transportadora t = new Transportadora();
                t.setNombre(nombre);
                t.setNit(nitFinal);
                t.setTelefonoContacto(telFinal);
                t.setDireccion(dir.isEmpty() ? null : dir);
                t.setTipoServicio(servicio);
                t.setPrefijoGuia(prefijo);
                t.setActivo(true);
                transportadoraDAO.insertar(t);
            } else {
                if (!servicio.equals(editando.getTipoServicio())) {
                    validarCambioServicioEnBD(editando, servicio);
                }
                editando.setNombre(nombre);
                editando.setNit(nitFinal);
                editando.setTelefonoContacto(telFinal);
                editando.setDireccion(dir.isEmpty() ? null : dir);
                editando.setTipoServicio(servicio);
                editando.setPrefijoGuia(prefijo);
                transportadoraDAO.actualizar(editando);
            }
        }, principal::cargarTransportadorasAsync, () -> btnGuardarTrans.setDisable(false), "Error al guardar transportadora");
    }

    private String validarCambioServicioEnCache(Transportadora t, String nuevoServicio) {
        boolean pierdeEnvios = Transportadora.SERVICIO_RECEPCION.equals(nuevoServicio);
        boolean pierdeRecepciones = Transportadora.SERVICIO_ENVIO.equals(nuevoServicio);
        int envios = 0;
        int recepciones = 0;
        for (Operacion op : principal.getOperacionesCache()) {
            if (op.getIdTransportadora() == t.getId()) {
                if (op.esEnvio()) {
                    envios++;
                } else if (op.esRecepcion()) {
                    recepciones++;
                }
            }
        }
        if (pierdeEnvios && envios > 0) {
            return "No se puede cambiar a RECEPCION: " + t.getNombre() + " ya tiene " + envios + " envío(s) registrado(s).";
        }
        if (pierdeRecepciones && recepciones > 0) {
            return "No se puede cambiar a ENVIO: " + t.getNombre() + " ya tiene " + recepciones + " recepción(es) registrada(s).";
        }
        return null;
    }

    private void validarCambioServicioEnBD(Transportadora t, String nuevoServicio) {
        if (Transportadora.SERVICIO_RECEPCION.equals(nuevoServicio)) {
            int envios = operacionDAO.contarPorTransportadoraYTipo(t.getId(), Operacion.ENVIO);
            if (envios > 0) {
                throw new IllegalStateException("No se puede cambiar a RECEPCION: " + t.getNombre()
                        + " ya tiene " + envios + " envío(s) registrado(s).");
            }
        } else if (Transportadora.SERVICIO_ENVIO.equals(nuevoServicio)) {
            int recepciones = operacionDAO.contarPorTransportadoraYTipo(t.getId(), Operacion.RECEPCION);
            if (recepciones > 0) {
                throw new IllegalStateException("No se puede cambiar a ENVIO: " + t.getNombre()
                        + " ya tiene " + recepciones + " recepción(es) registrada(s).");
            }
        }
    }

    @FXML
    private void limpiarCamposTransportadora() {
        tblTransportadoras.getSelectionModel().clearSelection();
        transportadoraSeleccionada = null;
        txtTransNombre.clear();
        txtTransPrefijo.clear();
        txtTransNit.clear();
        txtTransTelefono.clear();
        txtTransDireccion.clear();
        cmbTransServicio.getItems().setAll(Transportadora.SERVICIO_ENVIO, Transportadora.SERVICIO_RECEPCION);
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

        if (!nuevoEstado) {
            int activas = 0;
            int total = 0;
            for (Operacion op : principal.getOperacionesCache()) {
                if (op.getIdTransportadora() == id) {
                    total++;
                    if (op.estaActiva()) {
                        activas++;
                    }
                }
            }
            if (activas > 0) {
                UIHelper.mostrarError("No se puede desactivar",
                        t.getNombre() + " tiene " + activas + " operación(es) activa(s) en estado REGISTRADO. Entrégalas o cancélalas antes de desactivarla.");
                return;
            }
            if (total > 0 && !UIHelper.confirmar("Desactivar Transportadora",
                    t.getNombre() + " tiene " + total + " operación(es) histórica(s). Al desactivarla dejará de aparecer para nuevas operaciones (el historial se conserva). ¿Desea continuar?")) {
                return;
            }
        }

        btnCambiarEstadoTrans.setDisable(true);
        principal.ejecutarEscrituraAsync(
                () -> {
                    if (!nuevoEstado) {
                        int activasBd = operacionDAO.contarActivasPorTransportadora(id);
                        if (activasBd > 0) {
                            throw new IllegalStateException(t.getNombre() + " tiene " + activasBd
                                    + " operación(es) activa(s) en estado REGISTRADO.");
                        }
                    }
                    transportadoraDAO.cambiarEstadoActivo(id, nuevoEstado);
                },
                principal::cargarTransportadorasAsync,
                () -> btnCambiarEstadoTrans.setDisable(false),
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
        if (Transportadora.SERVICIO_RECEPCION.equals(transportadoraSeleccionada.getTipoServicio())) {
            mostrarErrorTarifa("Las transportadoras de solo RECEPCION no utilizan tarifas de envío.");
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
        btnGuardarTarifa.setDisable(true);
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
        }, () -> btnGuardarTarifa.setDisable(false), "Error al guardar tarifa");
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
        btnEliminarTarifa.setDisable(true);
        principal.ejecutarEscrituraAsync(
                () -> tarifaDAO.eliminar(id),
                () -> {
                    limpiarCamposTarifa();
                    principal.cargarTarifasAsync();
                },
                () -> btnEliminarTarifa.setDisable(false),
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
