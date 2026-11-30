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
import javafx.stage.Stage;

public class LoginController {

    @FXML private TextField txtUsuario;
    @FXML private PasswordField txtPassword;
    @FXML private Label lblError;
    @FXML private Button btnIngresar;

    private final UsuarioDAO usuarioDAO = new UsuarioDAO();

    @FXML
    public void initialize() {
        // A2. Warm-up de Neon en segundo plano apenas se muestra la pantalla de Login
        Thread warmUpThread = new Thread(ConexionPostgresDatabase::warmUp, "ares-neon-warmup");
        warmUpThread.setDaemon(true);
        warmUpThread.start();
    }

    @FXML
    private void iniciarSesion(ActionEvent event) {
        if (btnIngresar != null && btnIngresar.isDisabled()) {
            return;
        }
        lblError.setVisible(false);
        String usr = txtUsuario.getText().trim();
        String pass = txtPassword.getText();

        if (usr.isBlank() || pass.isBlank()) {
            lblError.setText("Debe ingresar usuario y contraseña.");
            lblError.setVisible(true);
            return;
        }

        // Deshabilitar botón y mostrar estado mientras valida en segundo plano
        if (btnIngresar != null) {
            btnIngresar.setDisable(true);
            btnIngresar.setText("Ingresando...");
        }

        long t0 = System.nanoTime();
        Task<Usuario> loginTask = new Task<>() {
            @Override
            protected Usuario call() {
                return usuarioDAO.autenticar(usr, pass);
            }
        };

        loginTask.setOnSucceeded(e -> {
            restaurarBotonLogin();
            Usuario usuarioValido = loginTask.getValue();
            if (ConexionPostgresDatabase.DEBUG_TIEMPOS) {
                System.out.printf("[PERF] Validación de login completada en %.2f ms%n",
                        (System.nanoTime() - t0) / 1_000_000.0);
            }
            if (usuarioValido != null) {
                SesionActual.getInstancia().setUsuarioLogueado(usuarioValido);
                cargarPantallaPrincipal();
            } else {
                lblError.setText("Usuario o contraseña incorrectos.");
                lblError.setVisible(true);
            }
        });

        loginTask.setOnFailed(e -> {
            restaurarBotonLogin();
            Throwable ex = loginTask.getException();
            String msg = ex != null ? ex.getMessage() : "Error desconocido";
            lblError.setText("Error conectando a la BD: " + msg);
            lblError.setVisible(true);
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
        long t0 = System.nanoTime();
        try {
            Parent root = FXMLLoader.load(getClass().getResource("/vistas/principal.fxml"));
            Stage stage = (Stage) txtUsuario.getScene().getWindow();
            stage.getScene().setRoot(root);
            if (ConexionPostgresDatabase.DEBUG_TIEMPOS) {
                System.out.printf("[PERF] Ventana principal (FXML) mostrada en %.2f ms%n",
                        (System.nanoTime() - t0) / 1_000_000.0);
            }
        } catch (Exception e) {
            Throwable causa = e.getCause() != null ? e.getCause() : e;
            lblError.setText("Error al cargar vista: " + causa.getMessage());
            lblError.setVisible(true);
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
