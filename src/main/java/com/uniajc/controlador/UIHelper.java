package com.uniajc.controlador;

import com.uniajc.modelo.Operacion;
import com.uniajc.modelo.Usuario;
import com.uniajc.servicios.CalculadoraTarifaService;
import com.uniajc.servicios.ExportadorExcel;
import com.uniajc.servicios.ExportadorExcel.RegistroReporte;
import com.uniajc.servicios.ExportadorExcel.ResultadoExportacion;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.net.URL;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

public final class UIHelper {

    public static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    public static final DateTimeFormatter FORMATO_HORA = DateTimeFormatter.ofPattern("HH:mm");

    private static final ExecutorService DB_EXECUTOR = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "ares-bg-worker");
        t.setDaemon(true);
        return t;
    });

    public record DatosEntrega(String nombreReceptor, String documentoReceptor) {}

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
        Dialog<DatosEntrega> dialog = new Dialog<>();
        dialog.setTitle("Confirmar Entrega de Paquete");
        dialog.setHeaderText("Guía " + op.getGuia() + " — Destinatario: " + op.getDestinatario());
        aplicarTemaDialogo(dialog.getDialogPane());

        ButtonType btnConfirmar = new ButtonType("Confirmar Entrega", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(btnConfirmar, ButtonType.CANCEL);

        TextField txtReceptor = new TextField(op.getDestinatario() != null ? op.getDestinatario() : "");
        txtReceptor.setPromptText("Nombre completo de quien recibe");
        TextField txtDocumento = new TextField();
        txtDocumento.setPromptText("Cédula o documento de identidad");
        Label lblError = new Label();
        lblError.getStyleClass().add("texto-error");
        mostrarVisible(lblError, false);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));
        grid.add(new Label("Nombre de quien recibe:"), 0, 0);
        grid.add(txtReceptor, 1, 0);
        grid.add(new Label("Documento de identidad:"), 0, 1);
        grid.add(txtDocumento, 1, 1);
        grid.add(lblError, 0, 2, 2, 1);
        txtReceptor.setPrefWidth(260);
        txtDocumento.setPrefWidth(260);

        dialog.getDialogPane().setContent(grid);

        Button okButton = (Button) dialog.getDialogPane().lookupButton(btnConfirmar);
        okButton.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
            String rec = txtReceptor.getText() != null ? txtReceptor.getText().trim() : "";
            String doc = txtDocumento.getText() != null ? txtDocumento.getText().trim() : "";
            if (rec.isEmpty() || doc.isEmpty()) {
                lblError.setText("Nombre y documento del receptor son obligatorios.");
                mostrarVisible(lblError, true);
                event.consume();
            } else if (!doc.matches("[0-9A-Za-z.-]{5,30}")) {
                lblError.setText("Ingrese un documento válido (mínimo 5 caracteres).");
                mostrarVisible(lblError, true);
                event.consume();
            }
        });

        dialog.setResultConverter(btn -> {
            if (btn == btnConfirmar) {
                return new DatosEntrega(txtReceptor.getText().trim(), txtDocumento.getText().trim());
            }
            return null;
        });

        return dialog.showAndWait();
    }

    public static void mostrarDialogoExportacionExcel(Consumer<String> onEstado) {
        if (!esAdministradorActual()) {
            mostrarError("Acceso denegado", "Solo el Administrador tiene permiso para exportar reportes a Excel.");
            return;
        }

        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle("Reporte de Operaciones en Excel (RF-09)");
        dialog.setHeaderText("Filtra por rango de fechas, revisa la vista previa y genera Registros_ARES.xlsx");
        aplicarTemaDialogo(dialog.getDialogPane());
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);

        DatePicker dpDesde = new DatePicker(LocalDate.now(Operacion.ZONA).minusDays(7));
        DatePicker dpHasta = new DatePicker(LocalDate.now(Operacion.ZONA));
        Button btnVistaPrevia = new Button("Vista Previa");
        btnVistaPrevia.getStyleClass().add("btn-info");
        Button btnLimpiar = new Button("Todas las fechas");
        btnLimpiar.getStyleClass().add("btn-secondary");
        Button btnExportar = new Button("Exportar Excel");
        btnExportar.getStyleClass().add("btn-primary");

        Label lblResumen = new Label("Cargando vista previa...");
        lblResumen.setStyle("-fx-text-fill: #B3B3B3; -fx-font-size: 12px;");

        TableView<RegistroReporte> tabla = new TableView<>();
        configurarTabla(tabla);
        tabla.setPrefWidth(820);
        tabla.setPrefHeight(330);

        TableColumn<RegistroReporte, String> cFecha = new TableColumn<>("FECHA");
        cFecha.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getFecha() != null ? d.getValue().getFecha().format(FORMATO_FECHA) : ""));
        TableColumn<RegistroReporte, String> cGuia = new TableColumn<>("GUÍA");
        cGuia.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getGuia()));
        TableColumn<RegistroReporte, String> cTrans = new TableColumn<>("TRANSPORTADORA");
        cTrans.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getNombreTransportadora()));
        TableColumn<RegistroReporte, String> cTipo = new TableColumn<>("TIPO");
        cTipo.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getTipo()));
        TableColumn<RegistroReporte, String> cDest = new TableColumn<>("DESTINATARIO");
        cDest.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getDestinatario()));
        TableColumn<RegistroReporte, String> cUsu = new TableColumn<>("REGISTRÓ");
        cUsu.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getNombreUsuarioRegistro()));
        TableColumn<RegistroReporte, String> cEstado = new TableColumn<>("ESTADO");
        cEstado.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getEstado()));
        configurarColumnaEstadoOperacion(cEstado);
        TableColumn<RegistroReporte, String> cCosto = new TableColumn<>("COSTO");
        cCosto.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getCosto() != null ? CalculadoraTarifaService.formatearDinero(d.getValue().getCosto()) : "-"));

        tabla.getColumns().setAll(List.of(cFecha, cGuia, cTrans, cTipo, cDest, cUsu, cEstado, cCosto));
        ObservableList<RegistroReporte> items = FXCollections.observableArrayList();
        tabla.setItems(items);

        Runnable cargarPreview = () -> {
            LocalDate desde = dpDesde.getValue();
            LocalDate hasta = dpHasta.getValue();
            if (desde != null && hasta != null && desde.isAfter(hasta)) {
                lblResumen.setText("La fecha inicial no puede ser mayor que la fecha final.");
                return;
            }
            lblResumen.setText("Consultando registros...");
            Task<List<RegistroReporte>> task = new Task<>() {
                @Override
                protected List<RegistroReporte> call() {
                    return ExportadorExcel.consultarRegistrosParaVistaPrevia(desde, hasta);
                }
            };
            task.setOnSucceeded(e -> {
                List<RegistroReporte> lista = task.getValue();
                items.setAll(lista);
                BigDecimal total = BigDecimal.ZERO;
                for (RegistroReporte r : lista) {
                    if (r.getCosto() != null && !Operacion.CANCELADO.equals(r.getEstado())) {
                        total = total.add(r.getCosto());
                    }
                }
                lblResumen.setText("Vista previa: " + lista.size() + " operaciones | Total costos activos: "
                        + CalculadoraTarifaService.formatearDinero(total));
            });
            task.setOnFailed(e -> lblResumen.setText("Error al consultar vista previa."));
            DB_EXECUTOR.submit(task);
        };

        btnVistaPrevia.setOnAction(e -> cargarPreview.run());
        btnLimpiar.setOnAction(e -> {
            dpDesde.setValue(null);
            dpHasta.setValue(null);
            cargarPreview.run();
        });

        btnExportar.setOnAction(e -> {
            LocalDate desde = dpDesde.getValue();
            LocalDate hasta = dpHasta.getValue();
            if (desde != null && hasta != null && desde.isAfter(hasta)) {
                mostrarError("Rango inválido", "La fecha inicial no puede ser mayor que la fecha final.");
                return;
            }
            btnExportar.setDisable(true);
            btnExportar.setText("Exportando...");
            Task<ResultadoExportacion> task = new Task<>() {
                @Override
                protected ResultadoExportacion call() throws Exception {
                    return ExportadorExcel.exportarDesdeBaseDeDatos(desde, hasta);
                }
            };
            task.setOnSucceeded(ev -> {
                btnExportar.setDisable(false);
                btnExportar.setText("Exportar Excel");
                ResultadoExportacion res = task.getValue();
                if (onEstado != null) {
                    onEstado.accept("Excel actualizado: " + res.getTotalRegistros() + " registros");
                }
                mostrarMensaje("Excel Generado",
                        "Se generaron " + res.getTotalHojasTransportadora() + " hojas de transportadoras (+ hoja Resumen) con "
                        + res.getTotalRegistros() + " registros en:\n" + res.getArchivo().getAbsolutePath());
            });
            task.setOnFailed(ev -> {
                btnExportar.setDisable(false);
                btnExportar.setText("Exportar Excel");
                Throwable ex = task.getException();
                mostrarError("Error al exportar Excel",
                        ex != null && ex.getMessage() != null ? ex.getMessage() : "Cierra el archivo Excel e inténtalo de nuevo.");
            });
            DB_EXECUTOR.submit(task);
        });

        HBox barraFiltros = new HBox(10,
                new Label("Desde:"), dpDesde,
                new Label("Hasta:"), dpHasta,
                btnVistaPrevia, btnLimpiar, btnExportar);
        barraFiltros.setAlignment(Pos.CENTER_LEFT);

        VBox contenedor = new VBox(12, barraFiltros, lblResumen, tabla);
        contenedor.setPadding(new Insets(12));
        VBox.setVgrow(tabla, Priority.ALWAYS);

        dialog.getDialogPane().setContent(contenedor);
        cargarPreview.run();
        dialog.showAndWait();
    }
}
