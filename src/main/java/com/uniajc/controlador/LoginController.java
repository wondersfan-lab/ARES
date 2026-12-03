package com.uniajc.controlador;

import com.uniajc.config.ConexionPostgresDatabase;
import com.uniajc.dao.UsuarioDAO;
import com.uniajc.modelo.Usuario;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

public class LoginController {

    @FXML private StackPane rootLogin;
    @FXML private TextField txtUsuario;
    @FXML private PasswordField txtPassword;
    @FXML private Label lblError;
    @FXML private Button btnIngresar;

    private final UsuarioDAO usuarioDAO = new UsuarioDAO();
    private double xOffset = 0;
    private double yOffset = 0;

    @FXML
    public void initialize() {
        if (rootLogin != null) {
            rootLogin.setOnMousePressed(e -> {
                xOffset = e.getSceneX();
                yOffset = e.getSceneY();
            });
            rootLogin.setOnMouseDragged(e -> {
                Stage stage = (Stage) rootLogin.getScene().getWindow();
                stage.setX(e.getScreenX() - xOffset);
                stage.setY(e.getScreenY() - yOffset);
            });
        }

        Thread warmUpThread = new Thread(ConexionPostgresDatabase::warmUp, "ares-neon-warmup");
        warmUpThread.setDaemon(true);
        warmUpThread.start();
    }

    @FXML
    private void iniciarSesion(ActionEvent event) {
        if (btnIngresar != null && btnIngresar.isDisabled()) {
            return;
        }
        UIHelper.mostrarVisible(lblError, false);
        String usr = txtUsuario.getText() != null ? txtUsuario.getText().trim() : "";
        String pass = txtPassword.getText() != null ? txtPassword.getText() : "";

        if (usr.isBlank() || pass.isBlank()) {
            lblError.setText("Debe ingresar usuario y contraseña.");
            UIHelper.mostrarVisible(lblError, true);
            return;
        }

        if (btnIngresar != null) {
            btnIngresar.setDisable(true);
            btnIngresar.setText("Ingresando...");
        }

        Task<Usuario> loginTask = new Task<>() {
            @Override
            protected Usuario call() {
                return usuarioDAO.autenticar(usr, pass);
            }
        };

        loginTask.setOnSucceeded(e -> {
            restaurarBotonLogin();
            Usuario usuarioValido = loginTask.getValue();
            if (usuarioValido != null) {
                SesionActual.getInstancia().setUsuarioLogueado(usuarioValido);
                cargarPantallaPrincipal();
            } else {
                lblError.setText("Usuario o contraseña incorrectos.");
                UIHelper.mostrarVisible(lblError, true);
            }
        });

        loginTask.setOnFailed(e -> {
            restaurarBotonLogin();
            Throwable ex = loginTask.getException();
            String msg = ex != null ? ex.getMessage() : "Error desconocido";
            lblError.setText("Error conectando a la BD: " + msg);
            UIHelper.mostrarVisible(lblError, true);
        });

        Thread hiloLogin = new Thread(loginTask, "ares-login-task");
        hiloLogin.setDaemon(true);
        hiloLogin.start();
    }

    private void restaurarBotonLogin() {
        if (btnIngresar != null) {
            btnIngresar.setDisable(false);
            btnIngresar.setText("Iniciar Sesión");
        }
    }

    private void cargarPantallaPrincipal() {
        try {
            Parent root = FXMLLoader.load(getClass().getResource("/vistas/principal.fxml"));
            Stage stage = (Stage) txtUsuario.getScene().getWindow();
            stage.getScene().setRoot(root);
        } catch (Exception e) {
            Throwable causa = e.getCause() != null ? e.getCause() : e;
            lblError.setText("Error al cargar vista: " + causa.getMessage());
            UIHelper.mostrarVisible(lblError, true);
            e.printStackTrace();
        }
    }

    @FXML
    private void cerrarApp() {
        PrincipalController.cerrarExecutor();
        ConexionPostgresDatabase.closePool();
        Platform.exit();
        System.exit(0);
    }
}
