package com.uniajc.controlador;

import com.uniajc.modelo.Operacion;
import com.uniajc.modelo.Usuario;
import com.uniajc.servicios.CalculadoraTarifaService;
import com.uniajc.servicios.ExportadorExcel.ResultadoExportacion;
import com.uniajc.servicios.PaqueteService;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URL;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class UIHelper {

    public static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    public static final DateTimeFormatter FORMATO_HORA = DateTimeFormatter.ofPattern("HH:mm");

    private static final ExecutorService DB_EXECUTOR = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "ares-bg-worker");
        t.setDaemon(true);
        return t;
    });

    public record DatosEntrega(String nombreReceptor, String documentoReceptor, String notaVerificacion) {}

    private UIHelper() {}

    public static ExecutorService executor() {
        return DB_EXECUTOR;
    }

    public static void cerrarExecutor() {
        DB_EXECUTOR.shutdownNow();
    }

    public static boolean esAdministradorActual() {
        Usuario u = SesionActual.getInstancia().getUsuarioLogueado();
        return u != null && u.esAdministrador();
    }

    public static int obtenerIdUsuarioActual() {
        Usuario u = SesionActual.getInstancia().getUsuarioLogueado();
        return (u != null && u.getId() > 0) ? u.getId() : 1;
    }

    public static void mostrarVisible(Node nodo, boolean visible) {
        if (nodo != null) {
            nodo.setVisible(visible);
            nodo.setManaged(visible);
        }
    }

    public static void configurarTabla(TableView<?> tabla) {
        if (tabla != null) {
            tabla.setFixedCellSize(40.0);
            tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
            tabla.setPlaceholder(new Label("No hay registros para mostrar."));
        }
    }

    public static <T> void configurarColumnaDinero(TableColumn<T, BigDecimal> columna) {
        columna.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(BigDecimal item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) {
                    setText(null);
                    setStyle("");
                } else if (item == null) {
                    setText("-");
                    setStyle("-fx-text-fill: #727272;");
                } else {
                    setText(CalculadoraTarifaService.formatearDinero(item));
                    setStyle("-fx-text-fill: #1ED760; -fx-font-weight: bold;");
                }
            }
        });
    }

    public static <T> void configurarColumnaEstadoOperacion(TableColumn<T, String> columna) {
        columna.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String estado, boolean empty) {
                super.updateItem(estado, empty);
                if (empty || estado == null) {
                    setGraphic(null);
                    setText(null);
                } else {
                    Label badge = new Label(estado);
                    if (Operacion.ENTREGADO.equals(estado)) {
                        badge.getStyleClass().add("badge-entregado");
                    } else if (Operacion.CANCELADO.equals(estado)) {
                        badge.getStyleClass().add("badge-cancelado");
                    } else {
                        badge.getStyleClass().add("badge-registrado");
                    }
                    setText(null);
                    setGraphic(badge);
                }
            }
        });
    }

    public static <T> void configurarColumnaActivo(TableColumn<T, Boolean> columna) {
        columna.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(Boolean activo, boolean empty) {
                super.updateItem(activo, empty);
                if (empty || activo == null) {
                    setGraphic(null);
                    setText(null);
                } else {
                    Label badge = new Label(activo ? "ACTIVO" : "INACTIVO");
                    badge.getStyleClass().add(activo ? "badge-activo" : "badge-inactivo");
                    setText(null);
                    setGraphic(badge);
                }
            }
        });
    }

    public static void aplicarTemaDialogo(DialogPane pane) {
        URL css = UIHelper.class.getResource("/vistas/estilos.css");
        if (css != null && !pane.getStylesheets().contains(css.toExternalForm())) {
            pane.getStylesheets().add(css.toExternalForm());
        }
    }

    public static void mostrarMensaje(String titulo, String texto) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(titulo);
        alert.setHeaderText(null);
        alert.setContentText(texto);
        aplicarTemaDialogo(alert.getDialogPane());
        alert.showAndWait();
    }

    public static void mostrarError(String titulo, String texto) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(titulo);
        alert.setHeaderText(null);
        alert.setContentText(texto);
        aplicarTemaDialogo(alert.getDialogPane());
        alert.showAndWait();
    }

    public static boolean confirmar(String titulo, String texto) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle(titulo);
        alert.setHeaderText(null);
        alert.setContentText(texto);
        aplicarTemaDialogo(alert.getDialogPane());
        Optional<ButtonType> result = alert.showAndWait();
        return result.isPresent() && result.get() == ButtonType.OK;
    }

    public static Optional<DatosEntrega> solicitarDatosEntrega(Operacion op) {
        if (op.esEnvio()) {
            boolean confirmado = confirmar(
                    "Confirmar Entrega de Envío",
                    "¿Deseas confirmar que el envío " + op.getGuia() + " fue entregado?"
            );
            if (!confirmado) {
                return Optional.empty();
            }
            String receptor = (op.getDestinatario() != null && !op.getDestinatario().isBlank())
                    ? op.getDestinatario().trim() : "Destinatario";
            String documento = (op.getDocumentoDestinatario() != null && !op.getDocumentoDestinatario().isBlank())
                    ? op.getDocumentoDestinatario().trim() : "Confirmado";
            return Optional.of(new DatosEntrega(receptor, documento, null));
        }

        Dialog<DatosEntrega> dialog = new Dialog<>();
        dialog.setTitle("Confirmar Entrega de Paquete");
        String rem = op.getRemitente() != null ? op.getRemitente() : "-";
        String dest = op.getDestinatario() != null ? op.getDestinatario() : "-";
        dialog.setHeaderText("Guía " + op.getGuia() + " | Remitente: " + rem + " | Destinatario: " + dest);
        aplicarTemaDialogo(dialog.getDialogPane());

        ButtonType btnConfirmar = new ButtonType("Confirmar Entrega", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(btnConfirmar, ButtonType.CANCEL);

        TextField txtReceptor = new TextField();
        txtReceptor.setPromptText("Nombre completo de quien reclama");
        TextField txtDocumento = new TextField();
        txtDocumento.setPromptText("Cédula de quien reclama (6 a 10 dígitos)");
        Label lblError = new Label();
        lblError.getStyleClass().add("texto-error");
        mostrarVisible(lblError, false);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));
        grid.add(new Label("Nombre de quien reclama:"), 0, 0);
        grid.add(txtReceptor, 1, 0);
        grid.add(new Label("Cédula de quien reclama:"), 0, 1);
        grid.add(txtDocumento, 1, 1);
        grid.add(lblError, 0, 2, 2, 1);
        txtReceptor.setPrefWidth(270);
        txtDocumento.setPrefWidth(270);

        dialog.getDialogPane().setContent(grid);

        final String[] notaVerificacionHolder = new String[1];
        final String[] docNormalizadoHolder = new String[1];

        Button okButton = (Button) dialog.getDialogPane().lookupButton(btnConfirmar);
        okButton.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
            notaVerificacionHolder[0] = null;
            String rec;
            try {
                rec = PaqueteService.validarNombrePersonaObligatorio(txtReceptor.getText(), "nombre de quien reclama");
            } catch (IllegalArgumentException ex) {
                lblError.setText(ex.getMessage());
                mostrarVisible(lblError, true);
                event.consume();
                return;
            }
            String doc = txtDocumento.getText() != null ? txtDocumento.getText().trim() : "";
            String docNorm;
            try {
                docNorm = PaqueteService.validarCedulaObligatoria(doc);
            } catch (IllegalArgumentException ex) {
                lblError.setText(ex.getMessage());
                mostrarVisible(lblError, true);
                event.consume();
                return;
            }
            docNormalizadoHolder[0] = docNorm;

            if (op.getDocumentoDestinatario() != null && !op.getDocumentoDestinatario().isBlank()) {
                if (!PaqueteService.cedulasCoinciden(op.getDocumentoDestinatario(), docNorm)) {
                    boolean continuar = confirmar(
                            "Verificación de cédula",
                            "La cédula ingresada no coincide con la del destinatario registrado.\n\n"
                                    + "Cédula registrada: " + op.getDocumentoDestinatario() + "\n"
                                    + "Cédula ingresada: " + docNorm + "\n\n"
                                    + "¿Desea continuar con la entrega y dejar constancia en observaciones?"
                    );
                    if (!continuar) {
                        event.consume();
                        return;
                    }
                    notaVerificacionHolder[0] = "Entrega verificada con cédula diferente (registrada: "
                            + op.getDocumentoDestinatario() + ", reclamó: " + docNorm + ")";
                }
            }
        });

        dialog.setResultConverter(btn -> {
            if (btn == btnConfirmar) {
                String docFinal = docNormalizadoHolder[0] != null
                        ? docNormalizadoHolder[0]
                        : PaqueteService.normalizarCedula(txtDocumento.getText());
                return new DatosEntrega(txtReceptor.getText().trim(), docFinal, notaVerificacionHolder[0]);
            }
            return null;
        });

        return dialog.showAndWait();
    }

    public static void mostrarExitoExcelConAbrir(ResultadoExportacion res) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Excel Actualizado");
        alert.setHeaderText(null);
        alert.setContentText("Se actualizaron " + res.getTotalHojasTransportadora()
                + " hojas de transportadoras (+ hoja Resumen) con "
                + res.getTotalRegistros() + " registros en:\n"
                + res.getArchivo().getAbsolutePath());
        aplicarTemaDialogo(alert.getDialogPane());

        ButtonType btnAbrir = new ButtonType("Abrir archivo", ButtonBar.ButtonData.LEFT);
        ButtonType btnCerrar = new ButtonType("Cerrar", ButtonBar.ButtonData.OK_DONE);
        alert.getButtonTypes().setAll(btnAbrir, btnCerrar);

        Optional<ButtonType> respuesta = alert.showAndWait();
        if (respuesta.isPresent() && respuesta.get() == btnAbrir) {
            abrirArchivoSistema(res.getArchivo());
        }
    }

    private static void abrirArchivoSistema(File archivo) {
        if (archivo == null || !archivo.exists()) {
            mostrarError("Archivo no encontrado", "No se encontró el archivo de Excel para abrirlo.");
            return;
        }
        if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
            mostrarMensaje("Abrir archivo", "El entorno actual no permite abrir archivos automáticamente. Ruta:\n"
                    + archivo.getAbsolutePath());
            return;
        }
        DB_EXECUTOR.submit(() -> {
            try {
                Desktop.getDesktop().open(archivo);
            } catch (IOException | UnsupportedOperationException ex) {
                javafx.application.Platform.runLater(() ->
                        mostrarError("No se pudo abrir el archivo",
                                "Abre el archivo manualmente en:\n" + archivo.getAbsolutePath()));
            }
        });
    }
}
