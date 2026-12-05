package com.uniajc.controlador;

import com.uniajc.dao.UsuarioDAO;
import com.uniajc.modelo.Usuario;
import com.uniajc.servicios.PaqueteService;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;

import java.util.List;

public class UsuariosController {

    @FXML private TextField txtUsuNombre;
    @FXML private TextField txtUsuLogin;
    @FXML private PasswordField txtUsuContrasena;
    @FXML private TextField txtUsuTelefono;
    @FXML private TextField txtUsuEmail;
    @FXML private ComboBox<String> cmbUsuRol;
    @FXML private Button btnGuardarUsuario;
    @FXML private Button btnCambiarEstadoUsuario;
    @FXML private Label lblErrorUsuario;

    @FXML private TableView<Usuario> tblUsuarios;
    @FXML private TableColumn<Usuario, Integer> colUsuId;
    @FXML private TableColumn<Usuario, String> colUsuNombre;
    @FXML private TableColumn<Usuario, String> colUsuLogin;
    @FXML private TableColumn<Usuario, String> colUsuTelefono;
    @FXML private TableColumn<Usuario, String> colUsuEmail;
    @FXML private TableColumn<Usuario, String> colUsuRol;
    @FXML private TableColumn<Usuario, Boolean> colUsuActivo;

    private final UsuarioDAO usuarioDAO = new UsuarioDAO();
    private final ObservableList<Usuario> listaUsuarios = FXCollections.observableArrayList();
    private PrincipalController principal;
    private Usuario usuarioEditando = null;

    public void configurar(PrincipalController principal) {
        this.principal = principal;

        cmbUsuRol.getItems().setAll(Usuario.ADMINISTRADOR, Usuario.OPERADOR);
        cmbUsuRol.setValue(Usuario.OPERADOR);

        UIHelper.configurarTabla(tblUsuarios);
        colUsuId.setCellValueFactory(new PropertyValueFactory<>("id"));
        colUsuNombre.setCellValueFactory(new PropertyValueFactory<>("nombre"));
        colUsuLogin.setCellValueFactory(new PropertyValueFactory<>("login"));
        colUsuTelefono.setCellValueFactory(new PropertyValueFactory<>("telefono"));
        colUsuEmail.setCellValueFactory(new PropertyValueFactory<>("email"));
        colUsuRol.setCellValueFactory(new PropertyValueFactory<>("rol"));
        colUsuActivo.setCellValueFactory(new PropertyValueFactory<>("activo"));
        UIHelper.configurarColumnaActivo(colUsuActivo);
        tblUsuarios.setItems(listaUsuarios);
    }

    public void actualizarUsuarios(List<Usuario> usuarios) {
        listaUsuarios.setAll(usuarios);
    }

    @FXML
    private void guardarUsuario() {
        ocultarError();
        if (!UIHelper.esAdministradorActual()) {
            return;
        }

        String nombre;
        String login;
        String telValidado;
        String emailValidado;
        try {
            nombre = PaqueteService.validarNombrePersonaObligatorio(txtUsuNombre.getText(), "nombre completo");
            login = PaqueteService.validarLoginUsuario(txtUsuLogin.getText());
            telValidado = PaqueteService.validarTelefonoOpcional(txtUsuTelefono.getText());
            emailValidado = PaqueteService.validarEmailOpcional(txtUsuEmail.getText());
        } catch (IllegalArgumentException ex) {
            mostrarError(ex.getMessage());
            return;
        }
        String pass = txtUsuContrasena.getText() != null ? txtUsuContrasena.getText() : "";
        String rol = cmbUsuRol.getValue();

        if (usuarioEditando == null && pass.length() < 6) {
            mostrarError("La contraseña es obligatoria y debe tener al menos 6 caracteres.");
            return;
        }
        if (usuarioEditando != null && !pass.isEmpty() && pass.length() < 6) {
            mostrarError("La nueva contraseña debe tener al menos 6 caracteres.");
            return;
        }
        if (rol == null || rol.isBlank()) {
            mostrarError("Seleccione el rol del usuario.");
            return;
        }

        for (Usuario otro : listaUsuarios) {
            if (usuarioEditando != null && otro.getId() == usuarioEditando.getId()) {
                continue;
            }
            if (otro.getLogin() != null && login.equalsIgnoreCase(otro.getLogin())) {
                mostrarError("El usuario (login) '" + login + "' ya está registrado.");
                return;
            }
            if (emailValidado != null && otro.getEmail() != null && emailValidado.equalsIgnoreCase(otro.getEmail())) {
                mostrarError("El correo electrónico '" + emailValidado + "' ya pertenece a otro usuario.");
                return;
            }
            if (telValidado != null && otro.getTelefono() != null && telValidado.equals(otro.getTelefono().trim())) {
                mostrarError("El teléfono '" + telValidado + "' ya pertenece a otro usuario.");
                return;
            }
        }

        Usuario editando = usuarioEditando;
        String nombreFinal = nombre;
        String loginFinal = login;
        String telFinal = telValidado;
        String emailFinal = emailValidado;
        btnGuardarUsuario.setDisable(true);
        principal.ejecutarEscrituraAsync(() -> {
            if (editando == null) {
                Usuario u = new Usuario();
                u.setNombre(nombreFinal);
                u.setLogin(loginFinal);
                u.setContrasenaHash(pass);
                u.setTelefono(telFinal);
                u.setEmail(emailFinal);
                u.setRol(rol);
                u.setActivo(true);
                usuarioDAO.insertar(u);
            } else {
                editando.setNombre(nombreFinal);
                editando.setLogin(loginFinal);
                editando.setContrasenaHash(pass.isEmpty() ? null : pass);
                editando.setTelefono(telFinal);
                editando.setEmail(emailFinal);
                editando.setRol(rol);
                usuarioDAO.actualizar(editando);
            }
        }, () -> {
            limpiarCamposUsuario();
            principal.cargarUsuariosAsync();
        }, () -> btnGuardarUsuario.setDisable(false), "Error al guardar usuario");
    }

    @FXML
    private void cargarUsuarioSeleccionado() {
        if (!UIHelper.esAdministradorActual()) {
            return;
        }
        Usuario u = tblUsuarios.getSelectionModel().getSelectedItem();
        if (u == null) {
            UIHelper.mostrarMensaje("Selección requerida", "Seleccione un usuario de la tabla.");
            return;
        }
        usuarioEditando = u;
        txtUsuNombre.setText(u.getNombre());
        txtUsuLogin.setText(u.getLogin());
        txtUsuContrasena.clear();
        txtUsuContrasena.setPromptText("Nueva clave (opcional)");
        txtUsuTelefono.setText(u.getTelefono() != null ? u.getTelefono() : "");
        txtUsuEmail.setText(u.getEmail() != null ? u.getEmail() : "");
        cmbUsuRol.setValue(u.getRol());
    }

    @FXML
    private void limpiarCamposUsuario() {
        usuarioEditando = null;
        txtUsuNombre.clear();
        txtUsuLogin.clear();
        txtUsuContrasena.clear();
        txtUsuContrasena.setPromptText("Contraseña");
        txtUsuTelefono.clear();
        txtUsuEmail.clear();
        cmbUsuRol.setValue(Usuario.OPERADOR);
        ocultarError();
    }

    @FXML
    private void cambiarEstadoUsuarioSeleccionado() {
        if (!UIHelper.esAdministradorActual()) {
            return;
        }
        Usuario u = tblUsuarios.getSelectionModel().getSelectedItem();
        if (u == null) {
            UIHelper.mostrarMensaje("Selección requerida", "Seleccione un usuario de la tabla.");
            return;
        }
        if (u.getId() == UIHelper.obtenerIdUsuarioActual() && u.isActivo()) {
            UIHelper.mostrarError("Operación no permitida", "No puede desactivar su propia cuenta mientras tiene sesión activa.");
            return;
        }
        boolean nuevoEstado = !u.isActivo();
        int id = u.getId();
        btnCambiarEstadoUsuario.setDisable(true);
        principal.ejecutarEscrituraAsync(
                () -> usuarioDAO.cambiarEstadoActivo(id, nuevoEstado),
                principal::cargarUsuariosAsync,
                () -> btnCambiarEstadoUsuario.setDisable(false),
                "Error al cambiar estado del usuario"
        );
    }

    private void mostrarError(String msg) {
        lblErrorUsuario.setText(msg);
        UIHelper.mostrarVisible(lblErrorUsuario, true);
    }

    private void ocultarError() {
        lblErrorUsuario.setText("");
        UIHelper.mostrarVisible(lblErrorUsuario, false);
    }
}
