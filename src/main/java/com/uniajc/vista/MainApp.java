package com.uniajc.vista;

import com.uniajc.config.ConexionPostgresDatabase;
import com.uniajc.controlador.PrincipalController;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

import java.io.InputStream;
import java.net.URL;

public class MainApp {

    public static void main(String[] args) {
        ConexionPostgresDatabase.warmUpAsync();
        Application.launch(FxApp.class, args);
    }

    public static class FxApp extends Application {

        @Override
        public void start(Stage primaryStage) throws Exception {
            URL rutaFxml = getClass().getResource("/vistas/login.fxml");
            if (rutaFxml == null) {
                System.err.println("CRÍTICO: No se encontró login.fxml");
                System.exit(1);
            }

            Parent root = FXMLLoader.load(rutaFxml);
            Scene scene = new Scene(root, 1280, 820);
            scene.setFill(Color.TRANSPARENT);

            primaryStage.setTitle("ARES LOGÍSTICA");
            try (InputStream iconoStream = getClass().getResourceAsStream("/vistas/ares_logo.png")) {
                if (iconoStream != null) {
                    primaryStage.getIcons().add(new Image(iconoStream));
                }
            }
            primaryStage.setScene(scene);
            primaryStage.setMinWidth(1050);
            primaryStage.setMinHeight(680);

            primaryStage.initStyle(StageStyle.TRANSPARENT);
            primaryStage.centerOnScreen();
            primaryStage.show();
        }

        @Override
        public void stop() {
            PrincipalController.cerrarExecutor();
            ConexionPostgresDatabase.closePool();
        }
    }
}
