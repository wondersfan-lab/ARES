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
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Servicio encargado de generar y actualizar el archivo Registros_ARES.xlsx
 * desde la base de datos (una sola consulta con JOIN), creando una hoja Resumen
 * y una hoja independiente por cada transportadora registrada.
 */
public class ExportadorExcel {

    public static final String NOMBRE_ARCHIVO = "Registros_ARES.xlsx";
    private static final String NOMBRE_ARCHIVO_TMP = "Registros_ARES.xlsx.tmp";

    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter FORMATO_HORA = DateTimeFormatter.ofPattern("HH:mm:ss");

    private static final String[] CABECERAS_OPERACION = {
        "ID", "GUÍA", "TIPO", "ID TRANSPORTADORA", "ID USUARIO",
        "REMITENTE", "DESTINATARIO", "PESO (KG)", "COSTO ($)",
        "ESTADO", "FECHA", "HORA", "OBSERVACIONES"
    };

    // Anchos fijos en unidades de 1/256 de carácter (sin usar autoSizeColumn)
    private static final int[] ANCHOS_COLUMNAS = {
        10 * 256, // ID
        20 * 256, // GUÍA
        16 * 256, // TIPO
        22 * 256, // ID TRANSPORTADORA
        15 * 256, // ID USUARIO
        28 * 256, // REMITENTE
        28 * 256, // DESTINATARIO
        15 * 256, // PESO (KG)
        20 * 256, // COSTO ($)
        16 * 256, // ESTADO
        16 * 256, // FECHA
        14 * 256, // HORA
        36 * 256  // OBSERVACIONES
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

    private static class GrupoTransportadora {
        final int idTransportadora;
        final String nombreTransportadora;
        final List<Operacion> operaciones = new ArrayList<>();

        GrupoTransportadora(int idTransportadora, String nombreTransportadora) {
            this.idTransportadora = idTransportadora;
            this.nombreTransportadora = nombreTransportadora;
        }
    }

    /**
     * Consulta todas las transportadoras y sus operaciones en una sola consulta con LEFT JOIN
     * y regenera Registros_ARES.xlsx de manera atómica mediante un archivo temporal.
     */
    public static ResultadoExportacion exportarDesdeBaseDeDatos() throws IOException {
        long t0 = System.nanoTime();
        Map<Integer, GrupoTransportadora> grupos = consultarOperacionesPorTransportadoraJoin();
        Path rutaFinal = Paths.get(NOMBRE_ARCHIVO);
        Path rutaTemp = Paths.get(NOMBRE_ARCHIVO_TMP);

        int totalOperaciones = 0;

        try (Workbook workbook = new XSSFWorkbook()) {
            DataFormat dataFormat = workbook.createDataFormat();
            short formatoMoneda = dataFormat.getFormat("$ #,##0");

            // Estilo de cabecera: fondo oscuro ejecutivo, texto blanco en negrita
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

            // Estilo de celdas de datos
            CellStyle estiloDatos = workbook.createCellStyle();
            estiloDatos.setAlignment(HorizontalAlignment.CENTER);
            estiloDatos.setVerticalAlignment(VerticalAlignment.CENTER);
            aplicarBordes(estiloDatos);

            // Estilo de moneda para costos
            CellStyle estiloCosto = workbook.createCellStyle();
            estiloCosto.cloneStyleFrom(estiloDatos);
            estiloCosto.setDataFormat(formatoMoneda);

            // Estilo para fila de totales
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

            // 1. Primera hoja: Resumen general por transportadora
            crearHojaResumen(workbook, grupos, estiloCabecera, estiloDatos, estiloCosto,
                    estiloTotalEtiqueta, estiloTotalCosto, nombresHojasUsados);

            // 2. Una hoja independiente por cada transportadora registrada
            for (GrupoTransportadora grupo : grupos.values()) {
                String nombreHoja = obtenerNombreHojaUnico(grupo.nombreTransportadora, nombresHojasUsados);
                Sheet hoja = workbook.createSheet(nombreHoja);

                // Cabecera
                Row filaCabecera = hoja.createRow(0);
                filaCabecera.setHeightInPoints(26f);
                for (int i = 0; i < CABECERAS_OPERACION.length; i++) {
                    Cell celda = filaCabecera.createCell(i);
                    celda.setCellValue(CABECERAS_OPERACION[i]);
                    celda.setCellStyle(estiloCabecera);
                    hoja.setColumnWidth(i, ANCHOS_COLUMNAS[i]);
                }

                // Filas de operaciones de esta transportadora
                int numFila = 1;
                double sumaCostos = 0.0;

                for (Operacion op : grupo.operaciones) {
                    totalOperaciones++;
                    Row fila = hoja.createRow(numFila++);
                    fila.setHeightInPoints(21f);

                    crearCeldaNumero(fila, 0, op.getId(), estiloDatos);
                    crearCeldaTexto(fila, 1, op.getGuia(), estiloDatos);
                    crearCeldaTexto(fila, 2, op.getTipo(), estiloDatos);
                    crearCeldaNumero(fila, 3, op.getIdTransportadora(), estiloDatos);
                    crearCeldaNumero(fila, 4, op.getIdUsuario(), estiloDatos);
                    crearCeldaTexto(fila, 5, op.getRemitente(), estiloDatos);
                    crearCeldaTexto(fila, 6, op.getDestinatario(), estiloDatos);

                    if (op.getPeso() != null) {
                        crearCeldaDecimal(fila, 7, op.getPeso().doubleValue(), estiloDatos);
                    } else {
                        crearCeldaTexto(fila, 7, "N/A", estiloDatos);
                    }

                    double costoOp = (op.getCosto() != null) ? op.getCosto().doubleValue() : 0.0;
                    if (!Operacion.CANCELADO.equals(op.getEstado())) {
                        sumaCostos += costoOp;
                    }
                    Cell celdaCosto = fila.createCell(8);
                    celdaCosto.setCellValue(costoOp);
                    celdaCosto.setCellStyle(estiloCosto);

                    crearCeldaTexto(fila, 9, op.getEstado(), estiloDatos);
                    crearCeldaTexto(fila, 10, op.getFecha() != null ? op.getFecha().format(FORMATO_FECHA) : "", estiloDatos);
                    crearCeldaTexto(fila, 11, op.getHora() != null ? op.getHora().format(FORMATO_HORA) : "", estiloDatos);
                    crearCeldaTexto(fila, 12, op.getObservaciones() != null ? op.getObservaciones() : "-", estiloDatos);
                }

                // Congelar cabecera y activar autofiltro
                hoja.createFreezePane(0, 1);
                int ultimaFilaFiltro = Math.max(0, numFila - 1);
                hoja.setAutoFilter(new CellRangeAddress(0, ultimaFilaFiltro, 0, CABECERAS_OPERACION.length - 1));

                // Fila de totales al final de la hoja
                Row filaTotal = hoja.createRow(numFila);
                filaTotal.setHeightInPoints(23f);
                for (int i = 0; i < CABECERAS_OPERACION.length; i++) {
                    Cell c = filaTotal.createCell(i);
                    c.setCellStyle(estiloTotalEtiqueta);
                }
                filaTotal.getCell(0).setCellValue("TOTAL");
                filaTotal.getCell(1).setCellValue(grupo.operaciones.size() + " operaciones");
                filaTotal.getCell(7).setCellValue("TOTAL COSTOS:");
                Cell celdaTotalCosto = filaTotal.getCell(8);
                celdaTotalCosto.setCellValue(sumaCostos);
                celdaTotalCosto.setCellStyle(estiloTotalCosto);
            }

            // Escribir primero al archivo temporal
            try (FileOutputStream fos = new FileOutputStream(rutaTemp.toFile())) {
                workbook.write(fos);
            }
        } catch (IOException e) {
            Files.deleteIfExists(rutaTemp);
            throw new IOException("Cierra el archivo de Excel e inténtalo de nuevo", e);
        }

        // Reemplazar atómicamente el archivo definitivo
        try {
            Files.move(rutaTemp, rutaFinal, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            Files.deleteIfExists(rutaTemp);
            throw new IOException("Cierra el archivo de Excel e inténtalo de nuevo", e);
        }

        if (ConexionPostgresDatabase.DEBUG_TIEMPOS) {
            System.out.printf("[PERF] ExportadorExcel generó %d hojas de transportadora (%d registros) en %.2f ms%n",
                    grupos.size(), totalOperaciones, (System.nanoTime() - t0) / 1_000_000.0);
        }

        return new ResultadoExportacion(rutaFinal.toFile().getAbsoluteFile(), grupos.size(), totalOperaciones);
    }

    /**
     * Método de compatibilidad que delega en la exportación completa desde la base de datos.
     */
    public static File exportarOperaciones(List<Operacion> operaciones) throws IOException {
        return exportarDesdeBaseDeDatos().getArchivo();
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
            "ID TRANSPORTADORA", "TRANSPORTADORA", "CANTIDAD DE OPERACIONES", "TOTAL COSTOS ($)"
        };
        int[] anchosResumen = {
            22 * 256, 30 * 256, 28 * 256, 24 * 256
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
        double totalGeneralCostos = 0.0;

        for (GrupoTransportadora g : grupos.values()) {
            Row fila = hoja.createRow(numFila++);
            fila.setHeightInPoints(21f);

            int cant = g.operaciones.size();
            double suma = 0.0;
            for (Operacion op : g.operaciones) {
                if (op.getCosto() != null && !Operacion.CANCELADO.equals(op.getEstado())) {
                    suma += op.getCosto().doubleValue();
                }
            }
            totalGeneralOps += cant;
            totalGeneralCostos += suma;

            crearCeldaNumero(fila, 0, g.idTransportadora, estiloDatos);
            crearCeldaTexto(fila, 1, g.nombreTransportadora, estiloDatos);
            crearCeldaNumero(fila, 2, cant, estiloDatos);

            Cell celdaSuma = fila.createCell(3);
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
        filaTotal.getCell(0).setCellValue("TOTAL GENERAL");
        filaTotal.getCell(1).setCellValue(grupos.size() + " transportadoras");
        filaTotal.getCell(2).setCellValue(totalGeneralOps);
        Cell celdaTotalCosto = filaTotal.getCell(3);
        celdaTotalCosto.setCellValue(totalGeneralCostos);
        celdaTotalCosto.setCellStyle(estiloTotalCosto);
    }

    /**
     * Una sola consulta con LEFT JOIN entre ares.transportadora y ares.operacion (sin N+1).
     */
    private static Map<Integer, GrupoTransportadora> consultarOperacionesPorTransportadoraJoin() {
        String sql = "SELECT t.id_transportadora AS trans_id, t.nombre AS trans_nombre, "
                   + "o.id_operacion, o.id_usuario, o.tipo, o.guia, o.fecha, o.hora, "
                   + "o.estado, o.remitente, o.destinatario, o.peso, o.costo, o.observaciones "
                   + "FROM ares.transportadora t "
                   + "LEFT JOIN ares.operacion o ON o.id_transportadora = t.id_transportadora "
                   + "ORDER BY t.id_transportadora ASC, o.fecha DESC, o.hora DESC, o.id_operacion DESC";

        Map<Integer, GrupoTransportadora> mapa = new LinkedHashMap<>();

        try (Connection conn = ConexionPostgresDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                int idTrans = rs.getInt("trans_id");
                String nomTrans = rs.getString("trans_nombre");

                GrupoTransportadora grupo = mapa.computeIfAbsent(
                        idTrans, k -> new GrupoTransportadora(idTrans, nomTrans));

                int idOperacion = rs.getInt("id_operacion");
                if (!rs.wasNull() && idOperacion > 0) {
                    Operacion op = new Operacion();
                    op.setId(idOperacion);
                    op.setIdTransportadora(idTrans);
                    op.setIdUsuario(rs.getInt("id_usuario"));
                    op.setTipo(rs.getString("tipo"));
                    op.setGuia(rs.getString("guia"));
                    op.setFecha(rs.getObject("fecha", LocalDate.class));
                    op.setHora(rs.getObject("hora", LocalTime.class));
                    op.setEstado(rs.getString("estado"));
                    op.setRemitente(rs.getString("remitente"));
                    op.setDestinatario(rs.getString("destinatario"));
                    op.setPeso(rs.getBigDecimal("peso"));
                    op.setCosto(rs.getBigDecimal("costo"));
                    op.setObservaciones(rs.getString("observaciones"));
                    grupo.operaciones.add(op);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error al consultar operaciones por transportadora para Excel: " + e.getMessage(), e);
        }

        return mapa;
    }

    /**
     * Limpia caracteres prohibidos por Excel (: \ / ? * [ ]), recorta a 31 caracteres
     * y evita colisiones agregando sufijos " (2)", " (3)".
     */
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
