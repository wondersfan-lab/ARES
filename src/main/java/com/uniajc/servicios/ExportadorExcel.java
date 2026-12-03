package com.uniajc.servicios;

import com.uniajc.config.ConexionPostgresDatabase;
import com.uniajc.modelo.Operacion;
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
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class ExportadorExcel {

    public static final String NOMBRE_ARCHIVO = "Registros_ARES.xlsx";
    private static final String NOMBRE_ARCHIVO_TMP = "Registros_ARES.xlsx.tmp";

    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter FORMATO_HORA = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final DateTimeFormatter FORMATO_FECHA_HORA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final String[] CABECERAS_OPERACION = {
        "ID", "GUÍA", "TIPO", "TRANSPORTADORA", "REGISTRADO POR",
        "REMITENTE", "DESTINATARIO", "TEL. DESTINATARIO", "PESO (KG)", "COSTO ($)",
        "ESTADO", "FECHA", "HORA", "RECEPTOR", "DOC. RECEPTOR",
        "ENTREGADO POR", "FECHA ENTREGA", "OBSERVACIONES"
    };

    private static final int[] ANCHOS_COLUMNAS = {
        10 * 256,
        18 * 256,
        14 * 256,
        20 * 256,
        24 * 256,
        24 * 256,
        24 * 256,
        18 * 256,
        14 * 256,
        18 * 256,
        15 * 256,
        14 * 256,
        12 * 256,
        22 * 256,
        18 * 256,
        22 * 256,
        20 * 256,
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
        private final String telefonoDestinatario;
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
                               String remitente, String destinatario, String telefonoDestinatario,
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
            this.telefonoDestinatario = telefonoDestinatario;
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
        public String getTelefonoDestinatario() { return telefonoDestinatario; }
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
        final List<RegistroReporte> operaciones = new ArrayList<>();

        GrupoTransportadora(int idTransportadora, String nombreTransportadora) {
            this.idTransportadora = idTransportadora;
            this.nombreTransportadora = nombreTransportadora;
        }
    }

    public static ResultadoExportacion exportarDesdeBaseDeDatos() throws IOException {
        return exportarDesdeBaseDeDatos(null, null);
    }

    public static ResultadoExportacion exportarDesdeBaseDeDatos(LocalDate fechaDesde, LocalDate fechaHasta) throws IOException {
        long t0 = System.nanoTime();
        Map<Integer, GrupoTransportadora> grupos = consultarOperacionesPorTransportadoraJoin(fechaDesde, fechaHasta);
        Path rutaFinal = Paths.get(NOMBRE_ARCHIVO);
        Path rutaTemp = Paths.get(NOMBRE_ARCHIVO_TMP);

        int totalOperaciones = 0;

        try (Workbook workbook = new XSSFWorkbook()) {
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

                Row filaCabecera = hoja.createRow(0);
                filaCabecera.setHeightInPoints(26f);
                for (int i = 0; i < CABECERAS_OPERACION.length; i++) {
                    Cell celda = filaCabecera.createCell(i);
                    celda.setCellValue(CABECERAS_OPERACION[i]);
                    celda.setCellStyle(estiloCabecera);
                    hoja.setColumnWidth(i, ANCHOS_COLUMNAS[i]);
                }

                int numFila = 1;
                double sumaCostos = 0.0;

                for (RegistroReporte reg : grupo.operaciones) {
                    totalOperaciones++;
                    Row fila = hoja.createRow(numFila++);
                    fila.setHeightInPoints(21f);

                    crearCeldaNumero(fila, 0, reg.getIdOperacion(), estiloDatos);
                    crearCeldaTexto(fila, 1, reg.getGuia(), estiloDatos);
                    crearCeldaTexto(fila, 2, reg.getTipo(), estiloDatos);
                    crearCeldaTexto(fila, 3, reg.getNombreTransportadora(), estiloDatos);
                    crearCeldaTexto(fila, 4, reg.getNombreUsuarioRegistro(), estiloDatos);
                    crearCeldaTexto(fila, 5, reg.getRemitente(), estiloDatos);
                    crearCeldaTexto(fila, 6, reg.getDestinatario(), estiloDatos);
                    crearCeldaTexto(fila, 7, reg.getTelefonoDestinatario() != null ? reg.getTelefonoDestinatario() : "-", estiloDatos);

                    if (reg.getPeso() != null) {
                        crearCeldaDecimal(fila, 8, reg.getPeso().doubleValue(), estiloDatos);
                    } else {
                        crearCeldaTexto(fila, 8, "N/A", estiloDatos);
                    }

                    double costoOp = reg.getCosto() != null ? reg.getCosto().doubleValue() : 0.0;
                    if (!Operacion.CANCELADO.equals(reg.getEstado())) {
                        sumaCostos += costoOp;
                    }
                    Cell celdaCosto = fila.createCell(9);
                    celdaCosto.setCellValue(costoOp);
                    celdaCosto.setCellStyle(estiloCosto);

                    crearCeldaTexto(fila, 10, reg.getEstado(), estiloDatos);
                    crearCeldaTexto(fila, 11, reg.getFecha() != null ? reg.getFecha().format(FORMATO_FECHA) : "", estiloDatos);
                    crearCeldaTexto(fila, 12, reg.getHora() != null ? reg.getHora().format(FORMATO_HORA) : "", estiloDatos);
                    crearCeldaTexto(fila, 13, reg.getNombreReceptor() != null ? reg.getNombreReceptor() : "-", estiloDatos);
                    crearCeldaTexto(fila, 14, reg.getDocumentoReceptor() != null ? reg.getDocumentoReceptor() : "-", estiloDatos);
                    crearCeldaTexto(fila, 15, reg.getNombreUsuarioEntrega() != null ? reg.getNombreUsuarioEntrega() : "-", estiloDatos);
                    String fechaEnt = reg.getFechaHoraEntrega() != null
                            ? reg.getFechaHoraEntrega().atZoneSameInstant(Operacion.ZONA).format(FORMATO_FECHA_HORA)
                            : "-";
                    crearCeldaTexto(fila, 16, fechaEnt, estiloDatos);
                    crearCeldaTexto(fila, 17, reg.getObservaciones() != null ? reg.getObservaciones() : "-", estiloDatos);
                }

                hoja.createFreezePane(0, 1);
                int ultimaFilaFiltro = Math.max(0, numFila - 1);
                hoja.setAutoFilter(new CellRangeAddress(0, ultimaFilaFiltro, 0, CABECERAS_OPERACION.length - 1));

                Row filaTotal = hoja.createRow(numFila);
                filaTotal.setHeightInPoints(23f);
                for (int i = 0; i < CABECERAS_OPERACION.length; i++) {
                    Cell c = filaTotal.createCell(i);
                    c.setCellStyle(estiloTotalEtiqueta);
                }
                filaTotal.getCell(0).setCellValue("TOTAL");
                filaTotal.getCell(1).setCellValue(grupo.operaciones.size() + " operaciones");
                filaTotal.getCell(8).setCellValue("TOTAL COSTOS:");
                Cell celdaTotalCosto = filaTotal.getCell(9);
                celdaTotalCosto.setCellValue(sumaCostos);
                celdaTotalCosto.setCellStyle(estiloTotalCosto);
            }

            try (FileOutputStream fos = new FileOutputStream(rutaTemp.toFile())) {
                workbook.write(fos);
            }
        } catch (IOException e) {
            Files.deleteIfExists(rutaTemp);
            throw new IOException("Cierra el archivo de Excel e inténtalo de nuevo", e);
        }

        try {
            Files.move(rutaTemp, rutaFinal, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            Files.deleteIfExists(rutaTemp);
            throw new IOException("Cierra el archivo de Excel e inténtalo de nuevo", e);
        }

        if (ConexionPostgresDatabase.DEBUG_TIEMPOS) {
            System.out.printf("[PERF] ExportadorExcel generó %d hojas (%d registros) en %.2f ms%n",
                    grupos.size(), totalOperaciones, (System.nanoTime() - t0) / 1_000_000.0);
        }

        return new ResultadoExportacion(rutaFinal.toFile().getAbsoluteFile(), grupos.size(), totalOperaciones);
    }

    public static File exportarOperaciones(List<Operacion> operaciones) throws IOException {
        return exportarDesdeBaseDeDatos().getArchivo();
    }

    public static List<RegistroReporte> consultarRegistrosParaVistaPrevia(LocalDate fechaDesde, LocalDate fechaHasta) {
        Map<Integer, GrupoTransportadora> grupos = consultarOperacionesPorTransportadoraJoin(fechaDesde, fechaHasta);
        List<RegistroReporte> lista = new ArrayList<>();
        for (GrupoTransportadora g : grupos.values()) {
            lista.addAll(g.operaciones);
        }
        return lista;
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
                "SELECT t.id_transportadora AS trans_id, t.nombre AS trans_nombre, "
              + "o.id_operacion, o.tipo, o.guia, o.fecha, o.hora, o.estado, "
              + "o.remitente, o.destinatario, o.telefono_destinatario, o.peso, o.costo, o.observaciones, "
              + "o.fecha_hora_entrega, o.nombre_receptor, o.documento_receptor, "
              + "u.nombre AS usuario_registro, ue.nombre AS usuario_entrega "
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

                    GrupoTransportadora grupo = mapa.computeIfAbsent(
                            idTrans, k -> new GrupoTransportadora(idTrans, nomTrans));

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
                                rs.getString("telefono_destinatario"),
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
            throw new RuntimeException("Error al consultar operaciones por transportadora para Excel: " + e.getMessage(), e);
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
        celda.setCellValue(valor != null && !valor.isBlank() ? valor : "");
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
