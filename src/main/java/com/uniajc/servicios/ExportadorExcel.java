package com.uniajc.servicios;

import com.uniajc.config.ConexionPostgresDatabase;
import com.uniajc.modelo.Operacion;
import com.uniajc.modelo.Paquete;
import com.uniajc.modelo.Transportadora;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormat;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.WorkbookUtil;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import javax.swing.filechooser.FileSystemView;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class ExportadorExcel {

    public static final String NOMBRE_ARCHIVO = "Registros_ARES.xlsx";
    private static final String NOMBRE_ARCHIVO_TMP = "Registros_ARES.xlsx.tmp";
    public static final int LIMITE_CARACTERES_CELDA = 32_000;

    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    public static final String[] CABECERAS_ENVIO = {
        "FECHA", "GUÍA", "TIPO", "TRANSPORTADORA",
        "REMITENTE", "DESTINATARIO", "CÉDULA DESTINATARIO", "TEL. DESTINATARIO",
        "PRODUCTO", "DESCRIPCIÓN",
        "PESO (KG)", "COSTO ($)",
        "ESTADO", "OBSERVACIONES"
    };

    private static final int[] ANCHOS_ENVIO = {
        14 * 256,
        18 * 256,
        13 * 256,
        20 * 256,
        24 * 256,
        26 * 256,
        22 * 256,
        18 * 256,
        28 * 256,
        34 * 256,
        14 * 256,
        18 * 256,
        15 * 256,
        32 * 256
    };

    public static final String[] CABECERAS_RECEPCION = {
        "FECHA", "GUÍA", "TIPO", "TRANSPORTADORA",
        "REMITENTE", "DESTINATARIO", "CÉDULA DESTINATARIO", "TEL. DESTINATARIO",
        "PRODUCTO", "DESCRIPCIÓN",
        "ESTADO", "OBSERVACIONES"
    };

    private static final int[] ANCHOS_RECEPCION = {
        14 * 256,
        18 * 256,
        14 * 256,
        20 * 256,
        24 * 256,
        26 * 256,
        22 * 256,
        18 * 256,
        28 * 256,
        34 * 256,
        15 * 256,
        32 * 256
    };

    public static class ResultadoExportacion {
        private final File archivo;
        private final int totalHojasTransportadora;
        private final int totalRegistros;

        public ResultadoExportacion(File archivo, int totalHojasTransportadora, int totalRegistros) {
            this.archivo = archivo;
            this.totalHojasTransportadora = totalHojasTransportadora;
            this.totalRegistros = totalRegistros;
        }

        public File getArchivo() { return archivo; }
        public int getTotalHojasTransportadora() { return totalHojasTransportadora; }
        public int getTotalRegistros() { return totalRegistros; }
    }

    public static class RegistroReporte {
        private final int idOperacion;
        private final String guia;
        private final String tipo;
        private final int idTransportadora;
        private final String nombreTransportadora;
        private final String nombreUsuarioRegistro;
        private final String remitente;
        private final String destinatario;
        private final String documentoDestinatario;
        private final String telefonoDestinatario;
        private final String productos;
        private final String descripciones;
        private final BigDecimal peso;
        private final BigDecimal costo;
        private final String estado;
        private final LocalDate fecha;
        private final LocalTime hora;
        private final String nombreReceptor;
        private final String documentoReceptor;
        private final String nombreUsuarioEntrega;
        private final OffsetDateTime fechaHoraEntrega;
        private final String observaciones;

        public RegistroReporte(int idOperacion, String guia, String tipo, int idTransportadora,
                               String nombreTransportadora, String nombreUsuarioRegistro,
                               String remitente, String destinatario, String documentoDestinatario,
                               String telefonoDestinatario, String productos, String descripciones,
                               BigDecimal peso, BigDecimal costo, String estado, LocalDate fecha, LocalTime hora,
                               String nombreReceptor, String documentoReceptor, String nombreUsuarioEntrega,
                               OffsetDateTime fechaHoraEntrega, String observaciones) {
            this.idOperacion = idOperacion;
            this.guia = guia;
            this.tipo = tipo;
            this.idTransportadora = idTransportadora;
            this.nombreTransportadora = nombreTransportadora;
            this.nombreUsuarioRegistro = nombreUsuarioRegistro;
            this.remitente = remitente;
            this.destinatario = destinatario;
            this.documentoDestinatario = documentoDestinatario;
            this.telefonoDestinatario = telefonoDestinatario;
            this.productos = productos;
            this.descripciones = descripciones;
            this.peso = peso;
            this.costo = costo;
            this.estado = estado;
            this.fecha = fecha;
            this.hora = hora;
            this.nombreReceptor = nombreReceptor;
            this.documentoReceptor = documentoReceptor;
            this.nombreUsuarioEntrega = nombreUsuarioEntrega;
            this.fechaHoraEntrega = fechaHoraEntrega;
            this.observaciones = observaciones;
        }

        public int getIdOperacion() { return idOperacion; }
        public String getGuia() { return guia; }
        public String getTipo() { return tipo; }
        public int getIdTransportadora() { return idTransportadora; }
        public String getNombreTransportadora() { return nombreTransportadora; }
        public String getNombreUsuarioRegistro() { return nombreUsuarioRegistro; }
        public String getRemitente() { return remitente; }
        public String getDestinatario() { return destinatario; }
        public String getDocumentoDestinatario() { return documentoDestinatario; }
        public String getTelefonoDestinatario() { return telefonoDestinatario; }
        public String getProductos() { return productos; }
        public String getDescripciones() { return descripciones; }
        public BigDecimal getPeso() { return peso; }
        public BigDecimal getCosto() { return costo; }
        public String getEstado() { return estado; }
        public LocalDate getFecha() { return fecha; }
        public LocalTime getHora() { return hora; }
        public String getNombreReceptor() { return nombreReceptor; }
        public String getDocumentoReceptor() { return documentoReceptor; }
        public String getNombreUsuarioEntrega() { return nombreUsuarioEntrega; }
        public OffsetDateTime getFechaHoraEntrega() { return fechaHoraEntrega; }
        public String getObservaciones() { return observaciones; }
    }

    private static class GrupoTransportadora {
        final int idTransportadora;
        final String nombreTransportadora;
        final String tipoServicio;
        final List<RegistroReporte> operaciones = new ArrayList<>();

        GrupoTransportadora(int idTransportadora, String nombreTransportadora, String tipoServicio) {
            this.idTransportadora = idTransportadora;
            this.nombreTransportadora = nombreTransportadora;
            this.tipoServicio = tipoServicio;
        }

        boolean esHojaRecepcion() {
            if (Transportadora.SERVICIO_RECEPCION.equalsIgnoreCase(tipoServicio)) {
                return true;
            }
            if (Transportadora.SERVICIO_ENVIO.equalsIgnoreCase(tipoServicio)) {
                return false;
            }
            if (operaciones.isEmpty()) {
                return false;
            }
            for (RegistroReporte op : operaciones) {
                if (!Operacion.RECEPCION.equals(op.getTipo())) {
                    return false;
                }
            }
            return true;
        }
    }

    public static Path resolverRutaArchivoExcel() {
        Path escritorio = resolverDirectorioEscritorio();
        if (escritorio != null && Files.isDirectory(escritorio) && Files.isWritable(escritorio)) {
            return escritorio.resolve(NOMBRE_ARCHIVO).toAbsolutePath();
        }
        return Paths.get(NOMBRE_ARCHIVO).toAbsolutePath();
    }

    private static Path resolverDirectorioEscritorio() {
        try {
            File home = FileSystemView.getFileSystemView().getHomeDirectory();
            if (home != null && home.isDirectory()) {
                return home.toPath();
            }
        } catch (Exception ignored) {
        }
        String userHome = System.getProperty("user.home");
        if (userHome != null && !userHome.isBlank()) {
            Path base = Paths.get(userHome);
            Path[] candidatos = {
                base.resolve("OneDrive").resolve("Desktop"),
                base.resolve("OneDrive").resolve("Escritorio"),
                base.resolve("Desktop"),
                base.resolve("Escritorio")
            };
            for (Path p : candidatos) {
                if (Files.isDirectory(p)) {
                    return p;
                }
            }
        }
        return null;
    }

    public static ResultadoExportacion exportarDesdeBaseDeDatos() throws IOException {
        return exportarDesdeBaseDeDatos(null, null);
    }

    public static ResultadoExportacion exportarDesdeBaseDeDatos(LocalDate fechaDesde, LocalDate fechaHasta) throws IOException {
        long t0 = System.nanoTime();
        Map<Integer, GrupoTransportadora> grupos = consultarOperacionesPorTransportadoraJoin(fechaDesde, fechaHasta);
        Path rutaFinal = resolverRutaArchivoExcel();
        Path rutaTemp = rutaFinal.resolveSibling(NOMBRE_ARCHIVO_TMP);

        int totalOperaciones = contarOperaciones(grupos);

        try (Workbook workbook = construirWorkbook(grupos)) {
            try (FileOutputStream fos = new FileOutputStream(rutaTemp.toFile())) {
                workbook.write(fos);
            }
        } catch (IOException e) {
            borrarTemporalSilencioso(rutaTemp);
            throw new IOException("Cierra el archivo de Excel e inténtalo de nuevo", e);
        }

        try {
            Files.move(rutaTemp, rutaFinal, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            borrarTemporalSilencioso(rutaTemp);
            throw new IOException("Cierra el archivo de Excel e inténtalo de nuevo", e);
        }

        if (ConexionPostgresDatabase.DEBUG_TIEMPOS) {
            System.out.printf("[PERF] ExportadorExcel generó %d hojas (%d registros) en %.2f ms%n",
                    grupos.size(), totalOperaciones, (System.nanoTime() - t0) / 1_000_000.0);
        }

        return new ResultadoExportacion(rutaFinal.toFile().getAbsoluteFile(), grupos.size(), totalOperaciones);
    }

    public static Workbook construirWorkbookDesdeRegistros(List<RegistroReporte> registros) {
        Map<Integer, GrupoTransportadora> grupos = new LinkedHashMap<>();
        if (registros != null) {
            for (RegistroReporte reg : registros) {
                GrupoTransportadora g = grupos.computeIfAbsent(
                        reg.getIdTransportadora(),
                        k -> new GrupoTransportadora(reg.getIdTransportadora(), reg.getNombreTransportadora(), null)
                );
                g.operaciones.add(reg);
            }
        }
        return construirWorkbook(grupos);
    }

    private static int contarOperaciones(Map<Integer, GrupoTransportadora> grupos) {
        int total = 0;
        for (GrupoTransportadora g : grupos.values()) {
            total += g.operaciones.size();
        }
        return total;
    }

    private static void borrarTemporalSilencioso(Path rutaTemp) {
        try {
            Files.deleteIfExists(rutaTemp);
        } catch (IOException ignored) {
        }
    }

    private static Workbook construirWorkbook(Map<Integer, GrupoTransportadora> grupos) {
        Workbook workbook = new XSSFWorkbook();
        DataFormat dataFormat = workbook.createDataFormat();
        short formatoMoneda = dataFormat.getFormat("$ #,##0");

        CellStyle estiloCabecera = workbook.createCellStyle();
        estiloCabecera.setFillForegroundColor(IndexedColors.GREY_80_PERCENT.getIndex());
        estiloCabecera.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        estiloCabecera.setAlignment(HorizontalAlignment.CENTER);
        estiloCabecera.setVerticalAlignment(VerticalAlignment.CENTER);
        aplicarBordes(estiloCabecera);

        Font fuenteCabecera = workbook.createFont();
        fuenteCabecera.setBold(true);
        fuenteCabecera.setColor(IndexedColors.WHITE.getIndex());
        fuenteCabecera.setFontHeightInPoints((short) 11);
        estiloCabecera.setFont(fuenteCabecera);

        CellStyle estiloDatos = workbook.createCellStyle();
        estiloDatos.setAlignment(HorizontalAlignment.CENTER);
        estiloDatos.setVerticalAlignment(VerticalAlignment.CENTER);
        aplicarBordes(estiloDatos);

        CellStyle estiloDatosWrap = workbook.createCellStyle();
        estiloDatosWrap.cloneStyleFrom(estiloDatos);
        estiloDatosWrap.setWrapText(true);

        CellStyle estiloCosto = workbook.createCellStyle();
        estiloCosto.cloneStyleFrom(estiloDatos);
        estiloCosto.setDataFormat(formatoMoneda);

        CellStyle estiloTotalEtiqueta = workbook.createCellStyle();
        estiloTotalEtiqueta.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        estiloTotalEtiqueta.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        estiloTotalEtiqueta.setAlignment(HorizontalAlignment.CENTER);
        estiloTotalEtiqueta.setVerticalAlignment(VerticalAlignment.CENTER);
        aplicarBordes(estiloTotalEtiqueta);

        Font fuenteTotal = workbook.createFont();
        fuenteTotal.setBold(true);
        fuenteTotal.setFontHeightInPoints((short) 11);
        estiloTotalEtiqueta.setFont(fuenteTotal);

        CellStyle estiloTotalCosto = workbook.createCellStyle();
        estiloTotalCosto.cloneStyleFrom(estiloTotalEtiqueta);
        estiloTotalCosto.setDataFormat(formatoMoneda);

        Set<String> nombresHojasUsados = new HashSet<>();

        crearHojaResumen(workbook, grupos, estiloCabecera, estiloDatos, estiloCosto,
                estiloTotalEtiqueta, estiloTotalCosto, nombresHojasUsados);

        for (GrupoTransportadora grupo : grupos.values()) {
            String nombreHoja = obtenerNombreHojaUnico(grupo.nombreTransportadora, nombresHojasUsados);
            Sheet hoja = workbook.createSheet(nombreHoja);

            if (grupo.esHojaRecepcion()) {
                llenarHojaRecepcion(hoja, grupo, estiloCabecera, estiloDatos, estiloDatosWrap, estiloTotalEtiqueta);
            } else {
                llenarHojaEnvio(hoja, grupo, estiloCabecera, estiloDatos, estiloDatosWrap,
                        estiloCosto, estiloTotalEtiqueta, estiloTotalCosto);
            }
        }

        return workbook;
    }

    private static void llenarHojaEnvio(Sheet hoja,
                                        GrupoTransportadora grupo,
                                        CellStyle estiloCabecera,
                                        CellStyle estiloDatos,
                                        CellStyle estiloDatosWrap,
                                        CellStyle estiloCosto,
                                        CellStyle estiloTotalEtiqueta,
                                        CellStyle estiloTotalCosto) {
        Row filaCabecera = hoja.createRow(0);
        filaCabecera.setHeightInPoints(26f);
        for (int i = 0; i < CABECERAS_ENVIO.length; i++) {
            Cell celda = filaCabecera.createCell(i);
            celda.setCellValue(CABECERAS_ENVIO[i]);
            celda.setCellStyle(estiloCabecera);
            hoja.setColumnWidth(i, ANCHOS_ENVIO[i]);
        }

        int numFila = 1;
        double sumaCostos = 0.0;

        for (RegistroReporte reg : grupo.operaciones) {
            Row fila = hoja.createRow(numFila++);
            fila.setHeightInPoints(21f);

            crearCeldaTexto(fila, 0, reg.getFecha() != null ? reg.getFecha().format(FORMATO_FECHA) : "-", estiloDatos);
            crearCeldaTexto(fila, 1, reg.getGuia(), estiloDatos);
            crearCeldaTexto(fila, 2, reg.getTipo(), estiloDatos);
            crearCeldaTexto(fila, 3, reg.getNombreTransportadora(), estiloDatos);
            crearCeldaTexto(fila, 4, valorOGuion(reg.getRemitente()), estiloDatos);
            crearCeldaTexto(fila, 5, valorOGuion(reg.getDestinatario()), estiloDatos);
            crearCeldaTexto(fila, 6, valorOGuion(reg.getDocumentoDestinatario()), estiloDatos);
            crearCeldaTexto(fila, 7, valorOGuion(reg.getTelefonoDestinatario()), estiloDatos);
            crearCeldaTexto(fila, 8, valorOGuion(reg.getProductos()), estiloDatosWrap);
            crearCeldaTexto(fila, 9, valorOGuion(reg.getDescripciones()), estiloDatosWrap);

            if (reg.getPeso() != null) {
                crearCeldaDecimal(fila, 10, reg.getPeso().doubleValue(), estiloDatos);
            } else {
                crearCeldaTexto(fila, 10, "-", estiloDatos);
            }

            if (reg.getCosto() != null) {
                double costoOp = reg.getCosto().doubleValue();
                if (!Operacion.CANCELADO.equals(reg.getEstado())) {
                    sumaCostos += costoOp;
                }
                Cell celdaCosto = fila.createCell(11);
                celdaCosto.setCellValue(costoOp);
                celdaCosto.setCellStyle(estiloCosto);
            } else {
                crearCeldaTexto(fila, 11, "-", estiloDatos);
            }

            crearCeldaTexto(fila, 12, reg.getEstado(), estiloDatos);
            crearCeldaTexto(fila, 13, valorOVacio(reg.getObservaciones()), estiloDatosWrap);
        }

        hoja.createFreezePane(0, 1);
        int ultimaFilaFiltro = Math.max(0, numFila - 1);
        hoja.setAutoFilter(new CellRangeAddress(0, ultimaFilaFiltro, 0, CABECERAS_ENVIO.length - 1));

        Row filaTotal = hoja.createRow(numFila);
        filaTotal.setHeightInPoints(23f);
        for (int i = 0; i < CABECERAS_ENVIO.length; i++) {
            Cell c = filaTotal.createCell(i);
            c.setCellStyle(estiloTotalEtiqueta);
        }
        filaTotal.getCell(0).setCellValue("TOTAL");
        filaTotal.getCell(1).setCellValue(grupo.operaciones.size() + " operaciones");
        filaTotal.getCell(10).setCellValue("TOTAL COSTOS:");
        Cell celdaTotalCosto = filaTotal.getCell(11);
        celdaTotalCosto.setCellValue(sumaCostos);
        celdaTotalCosto.setCellStyle(estiloTotalCosto);
    }

    private static void llenarHojaRecepcion(Sheet hoja,
                                            GrupoTransportadora grupo,
                                            CellStyle estiloCabecera,
                                            CellStyle estiloDatos,
                                            CellStyle estiloDatosWrap,
                                            CellStyle estiloTotalEtiqueta) {
        Row filaCabecera = hoja.createRow(0);
        filaCabecera.setHeightInPoints(26f);
        for (int i = 0; i < CABECERAS_RECEPCION.length; i++) {
            Cell celda = filaCabecera.createCell(i);
            celda.setCellValue(CABECERAS_RECEPCION[i]);
            celda.setCellStyle(estiloCabecera);
            hoja.setColumnWidth(i, ANCHOS_RECEPCION[i]);
        }

        int numFila = 1;

        for (RegistroReporte reg : grupo.operaciones) {
            Row fila = hoja.createRow(numFila++);
            fila.setHeightInPoints(21f);

            crearCeldaTexto(fila, 0, reg.getFecha() != null ? reg.getFecha().format(FORMATO_FECHA) : "-", estiloDatos);
            crearCeldaTexto(fila, 1, reg.getGuia(), estiloDatos);
            crearCeldaTexto(fila, 2, reg.getTipo(), estiloDatos);
            crearCeldaTexto(fila, 3, reg.getNombreTransportadora(), estiloDatos);
            crearCeldaTexto(fila, 4, valorOGuion(reg.getRemitente()), estiloDatos);
            crearCeldaTexto(fila, 5, valorOGuion(reg.getDestinatario()), estiloDatos);
            crearCeldaTexto(fila, 6, valorOGuion(reg.getDocumentoDestinatario()), estiloDatos);
            crearCeldaTexto(fila, 7, valorOGuion(reg.getTelefonoDestinatario()), estiloDatos);
            crearCeldaTexto(fila, 8, productoOpcionalRecepcion(reg.getProductos()), estiloDatosWrap);
            crearCeldaTexto(fila, 9, valorOVacio(reg.getDescripciones()), estiloDatosWrap);
            crearCeldaTexto(fila, 10, reg.getEstado(), estiloDatos);
            crearCeldaTexto(fila, 11, valorOVacio(reg.getObservaciones()), estiloDatosWrap);
        }

        hoja.createFreezePane(0, 1);
        int ultimaFilaFiltro = Math.max(0, numFila - 1);
        hoja.setAutoFilter(new CellRangeAddress(0, ultimaFilaFiltro, 0, CABECERAS_RECEPCION.length - 1));

        Row filaTotal = hoja.createRow(numFila);
        filaTotal.setHeightInPoints(23f);
        for (int i = 0; i < CABECERAS_RECEPCION.length; i++) {
            Cell c = filaTotal.createCell(i);
            c.setCellStyle(estiloTotalEtiqueta);
        }
        filaTotal.getCell(0).setCellValue("TOTAL");
        filaTotal.getCell(1).setCellValue(grupo.operaciones.size() + " operaciones");
    }

    private static String productoOpcionalRecepcion(String productos) {
        if (productos == null || productos.isBlank()) {
            return "";
        }
        String limpio = productos.trim();
        if (limpio.equalsIgnoreCase(PaqueteService.PRODUCTO_SIN_ESPECIFICAR)
                || limpio.equalsIgnoreCase(PaqueteService.PRODUCTO_SIN_ESPECIFICAR + " x1")) {
            return "";
        }
        return limpio;
    }

    public static File exportarOperaciones(List<Operacion> operaciones) throws IOException {
        return exportarDesdeBaseDeDatos().getArchivo();
    }

    public static String truncarCelda(String valor) {
        if (valor == null) {
            return "";
        }
        if (valor.length() <= LIMITE_CARACTERES_CELDA) {
            return valor;
        }
        return valor.substring(0, LIMITE_CARACTERES_CELDA);
    }

    public static String agregarProductos(List<Paquete> paquetes) {
        if (paquetes == null || paquetes.isEmpty()) {
            return "-";
        }
        List<Paquete> ordenados = new ArrayList<>(paquetes);
        ordenados.sort(Comparator.comparingInt(Paquete::getId));
        StringBuilder sb = new StringBuilder();
        for (Paquete p : ordenados) {
            if (p == null || p.getNombreProducto() == null || p.getNombreProducto().isBlank()) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append("; ");
            }
            sb.append(p.getNombreProducto().trim()).append(" x").append(p.getCantidad());
        }
        return sb.length() > 0 ? truncarCelda(sb.toString()) : "-";
    }

    public static String agregarDescripciones(List<Paquete> paquetes) {
        if (paquetes == null || paquetes.isEmpty()) {
            return "-";
        }
        List<Paquete> ordenados = new ArrayList<>(paquetes);
        ordenados.sort(Comparator.comparingInt(Paquete::getId));
        StringBuilder sb = new StringBuilder();
        for (Paquete p : ordenados) {
            if (p == null || p.getDescripcion() == null || p.getDescripcion().isBlank()) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(" | ");
            }
            sb.append(p.getDescripcion().trim());
        }
        return sb.length() > 0 ? truncarCelda(sb.toString()) : "-";
    }

    private static String valorOGuion(String valor) {
        return (valor != null && !valor.isBlank()) ? valor : "-";
    }

    private static String valorOVacio(String valor) {
        return (valor != null && !valor.isBlank()) ? valor : "";
    }

    private static void crearHojaResumen(Workbook workbook,
                                         Map<Integer, GrupoTransportadora> grupos,
                                         CellStyle estiloCabecera,
                                         CellStyle estiloDatos,
                                         CellStyle estiloCosto,
                                         CellStyle estiloTotalEtiqueta,
                                         CellStyle estiloTotalCosto,
                                         Set<String> nombresHojasUsados) {
        String nombreResumen = obtenerNombreHojaUnico("Resumen", nombresHojasUsados);
        Sheet hoja = workbook.createSheet(nombreResumen);

        String[] cabecerasResumen = {
            "TRANSPORTADORA", "CANTIDAD DE OPERACIONES", "ENTREGADAS", "ACTIVAS", "TOTAL COSTOS ($)"
        };
        int[] anchosResumen = {
            28 * 256, 26 * 256, 18 * 256, 18 * 256, 24 * 256
        };

        Row filaCab = hoja.createRow(0);
        filaCab.setHeightInPoints(26f);
        for (int i = 0; i < cabecerasResumen.length; i++) {
            Cell c = filaCab.createCell(i);
            c.setCellValue(cabecerasResumen[i]);
            c.setCellStyle(estiloCabecera);
            hoja.setColumnWidth(i, anchosResumen[i]);
        }

        int numFila = 1;
        int totalGeneralOps = 0;
        int totalGeneralEntregadas = 0;
        int totalGeneralActivas = 0;
        double totalGeneralCostos = 0.0;

        for (GrupoTransportadora g : grupos.values()) {
            Row fila = hoja.createRow(numFila++);
            fila.setHeightInPoints(21f);

            int cant = g.operaciones.size();
            int entregadas = 0;
            int activas = 0;
            double suma = 0.0;
            for (RegistroReporte op : g.operaciones) {
                if (Operacion.ENTREGADO.equals(op.getEstado())) {
                    entregadas++;
                } else if (Operacion.REGISTRADO.equals(op.getEstado())) {
                    activas++;
                }
                if (op.getCosto() != null && !Operacion.CANCELADO.equals(op.getEstado())) {
                    suma += op.getCosto().doubleValue();
                }
            }
            totalGeneralOps += cant;
            totalGeneralEntregadas += entregadas;
            totalGeneralActivas += activas;
            totalGeneralCostos += suma;

            crearCeldaTexto(fila, 0, g.nombreTransportadora, estiloDatos);
            crearCeldaNumero(fila, 1, cant, estiloDatos);
            crearCeldaNumero(fila, 2, entregadas, estiloDatos);
            crearCeldaNumero(fila, 3, activas, estiloDatos);

            Cell celdaSuma = fila.createCell(4);
            celdaSuma.setCellValue(suma);
            celdaSuma.setCellStyle(estiloCosto);
        }

        hoja.createFreezePane(0, 1);
        hoja.setAutoFilter(new CellRangeAddress(0, Math.max(0, numFila - 1), 0, cabecerasResumen.length - 1));

        Row filaTotal = hoja.createRow(numFila);
        filaTotal.setHeightInPoints(23f);
        for (int i = 0; i < cabecerasResumen.length; i++) {
            Cell c = filaTotal.createCell(i);
            c.setCellStyle(estiloTotalEtiqueta);
        }
        filaTotal.getCell(0).setCellValue("TOTAL GENERAL (" + grupos.size() + " transportadoras)");
        filaTotal.getCell(1).setCellValue(totalGeneralOps);
        filaTotal.getCell(2).setCellValue(totalGeneralEntregadas);
        filaTotal.getCell(3).setCellValue(totalGeneralActivas);
        Cell celdaTotalCosto = filaTotal.getCell(4);
        celdaTotalCosto.setCellValue(totalGeneralCostos);
        celdaTotalCosto.setCellStyle(estiloTotalCosto);
    }

    private static Map<Integer, GrupoTransportadora> consultarOperacionesPorTransportadoraJoin(
            LocalDate fechaDesde, LocalDate fechaHasta) {
        StringBuilder sql = new StringBuilder(
                "SELECT t.id_transportadora AS trans_id, t.nombre AS trans_nombre, t.tipo_servicio AS trans_servicio, "
              + "o.id_operacion, o.tipo, o.guia, o.fecha, o.hora, o.estado, "
              + "o.remitente, o.destinatario, to_jsonb(o)->>'documento_destinatario' AS documento_destinatario, "
              + "o.telefono_destinatario, o.peso, o.costo, o.observaciones, "
              + "o.fecha_hora_entrega, o.nombre_receptor, o.documento_receptor, "
              + "u.nombre AS usuario_registro, ue.nombre AS usuario_entrega, "
              + "pq.productos, pq.descripciones "
              + "FROM ares.transportadora t "
              + "LEFT JOIN ares.operacion o ON o.id_transportadora = t.id_transportadora "
        );

        List<Object> params = new ArrayList<>();
        if (fechaDesde != null) {
            sql.append("AND o.fecha >= ? ");
            params.add(fechaDesde);
        }
        if (fechaHasta != null) {
            sql.append("AND o.fecha <= ? ");
            params.add(fechaHasta);
        }

        sql.append("LEFT JOIN ares.usuario u ON u.id_usuario = o.id_usuario ")
           .append("LEFT JOIN ares.usuario ue ON ue.id_usuario = o.id_usuario_entrega ")
           .append("LEFT JOIN LATERAL (")
           .append("SELECT string_agg(p.nombre_producto || ' x' || p.cantidad, '; ' ORDER BY p.id_paquete) AS productos, ")
           .append("string_agg(NULLIF(TRIM(p.descripcion), ''), ' | ' ORDER BY p.id_paquete) AS descripciones ")
           .append("FROM ares.paquete p WHERE p.id_operacion = o.id_operacion")
           .append(") pq ON TRUE ")
           .append("WHERE t.activo = TRUE OR o.id_operacion IS NOT NULL ")
           .append("ORDER BY t.id_transportadora ASC, o.fecha DESC, o.hora DESC, o.id_operacion DESC");

        Map<Integer, GrupoTransportadora> mapa = new LinkedHashMap<>();

        try (Connection conn = ConexionPostgresDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int idTrans = rs.getInt("trans_id");
                    String nomTrans = rs.getString("trans_nombre");
                    String tipoServicio = rs.getString("trans_servicio");

                    GrupoTransportadora grupo = mapa.computeIfAbsent(
                            idTrans, k -> new GrupoTransportadora(idTrans, nomTrans, tipoServicio));

                    int idOperacion = rs.getInt("id_operacion");
                    if (!rs.wasNull() && idOperacion > 0) {
                        RegistroReporte reg = new RegistroReporte(
                                idOperacion,
                                rs.getString("guia"),
                                rs.getString("tipo"),
                                idTrans,
                                nomTrans,
                                rs.getString("usuario_registro"),
                                rs.getString("remitente"),
                                rs.getString("destinatario"),
                                rs.getString("documento_destinatario"),
                                rs.getString("telefono_destinatario"),
                                rs.getString("productos"),
                                rs.getString("descripciones"),
                                rs.getBigDecimal("peso"),
                                rs.getBigDecimal("costo"),
                                rs.getString("estado"),
                                rs.getObject("fecha", LocalDate.class),
                                rs.getObject("hora", LocalTime.class),
                                rs.getString("nombre_receptor"),
                                rs.getString("documento_receptor"),
                                rs.getString("usuario_entrega"),
                                rs.getObject("fecha_hora_entrega", OffsetDateTime.class),
                                rs.getString("observaciones")
                        );
                        grupo.operaciones.add(reg);
                    }
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error al consultar la base de datos para generar el Excel.", e);
        }

        return mapa;
    }

    public static String obtenerNombreHojaUnico(String nombreOriginal, Set<String> nombresUsadosLower) {
        String limpio = (nombreOriginal == null ? "" : nombreOriginal)
                .replaceAll("[:\\\\/?*\\[\\]]", "-")
                .trim();
        if (limpio.isEmpty()) {
            limpio = "Transportadora";
        }

        String baseSegura = WorkbookUtil.createSafeSheetName(limpio).trim();
        if (baseSegura.isEmpty()) {
            baseSegura = "Transportadora";
        }
        if (baseSegura.length() > 31) {
            baseSegura = baseSegura.substring(0, 31).trim();
        }

        String candidato = baseSegura;
        int contador = 2;
        while (nombresUsadosLower.contains(candidato.toLowerCase(Locale.ROOT))) {
            String sufijo = " (" + contador + ")";
            int maxBase = 31 - sufijo.length();
            String recorte = baseSegura.length() > maxBase ? baseSegura.substring(0, maxBase).trim() : baseSegura;
            candidato = WorkbookUtil.createSafeSheetName(recorte + sufijo);
            contador++;
        }

        nombresUsadosLower.add(candidato.toLowerCase(Locale.ROOT));
        return candidato;
    }

    private static void crearCeldaTexto(Row fila, int columna, String valor, CellStyle estilo) {
        Cell celda = fila.createCell(columna);
        celda.setCellValue(valor != null && !valor.isBlank() ? truncarCelda(valor) : "");
        celda.setCellStyle(estilo);
    }

    private static void crearCeldaNumero(Row fila, int columna, int valor, CellStyle estilo) {
        Cell celda = fila.createCell(columna);
        celda.setCellValue(valor);
        celda.setCellStyle(estilo);
    }

    private static void crearCeldaDecimal(Row fila, int columna, double valor, CellStyle estilo) {
        Cell celda = fila.createCell(columna);
        celda.setCellValue(valor);
        celda.setCellStyle(estilo);
    }

    private static void aplicarBordes(CellStyle estilo) {
        estilo.setBorderTop(BorderStyle.THIN);
        estilo.setBorderBottom(BorderStyle.THIN);
        estilo.setBorderLeft(BorderStyle.THIN);
        estilo.setBorderRight(BorderStyle.THIN);
        short colorBorde = IndexedColors.GREY_40_PERCENT.getIndex();
        estilo.setTopBorderColor(colorBorde);
        estilo.setBottomBorderColor(colorBorde);
        estilo.setLeftBorderColor(colorBorde);
        estilo.setRightBorderColor(colorBorde);
    }
}
