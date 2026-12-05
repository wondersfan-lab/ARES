package com.uniajc.servicios;

import com.uniajc.modelo.Operacion;
import com.uniajc.modelo.Paquete;
import com.uniajc.servicios.ExportadorExcel.RegistroReporte;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ExportadorExcelTest {

    @Test
    void hojasDeEnvioYRecepcionUsanColumnasDiferenciadasYFechaDePrimero() throws Exception {
        Paquete p1 = new Paquete(1, 10, "Camiseta", "Talla M", 2);
        Paquete p2 = new Paquete(2, 10, "Bufanda", "   ", 1);
        Paquete p3 = new Paquete(3, 10, "Gorra", "Color negro", 3);

        String productosAgg = ExportadorExcel.agregarProductos(List.of(p3, p1, p2));
        String descAgg = ExportadorExcel.agregarDescripciones(List.of(p3, p1, p2));

        assertEquals("Camiseta x2; Bufanda x1; Gorra x3", productosAgg);
        assertEquals("Talla M | Color negro", descAgg);

        RegistroReporte envio = new RegistroReporte(
                10, "ENV-10452001", Operacion.ENVIO, 2, "Envía", "Administrador Inicial",
                "Tienda Sol", "Carlos Pérez Gómez", "1144012345", "3105551234",
                productosAgg, descAgg,
                new BigDecimal("2.50"), new BigDecimal("15000"), Operacion.REGISTRADO,
                LocalDate.of(2026, 12, 4), LocalTime.of(10, 30),
                null, null, null, null, "Sin novedad"
        );
        RegistroReporte recepcionOpcionalVacio = new RegistroReporte(
                11, "ML-4589120001", Operacion.RECEPCION, 1, "Mercado Libre", "Operador Uno",
                "Tienda Tech Colombia", "Ana Gómez Salazar", "1144098712", "3001112233",
                "Sin especificar x1", null,
                null, null, Operacion.REGISTRADO,
                LocalDate.of(2026, 12, 4), LocalTime.of(11, 0),
                null, null, null, null, null
        );

        try (Workbook wb = ExportadorExcel.construirWorkbookDesdeRegistros(List.of(envio, recepcionOpcionalVacio))) {
            Sheet resumen = wb.getSheet("Resumen");
            assertNotNull(resumen);
            Row filaEnvia = resumen.getRow(1);
            assertEquals("Envía", filaEnvia.getCell(0).getStringCellValue());
            assertEquals(1.0, filaEnvia.getCell(1).getNumericCellValue());
            assertEquals(15000.0, filaEnvia.getCell(4).getNumericCellValue());

            Row filaMl = resumen.getRow(2);
            assertEquals("Mercado Libre", filaMl.getCell(0).getStringCellValue());
            assertEquals(1.0, filaMl.getCell(1).getNumericCellValue());
            assertEquals(0.0, filaMl.getCell(4).getNumericCellValue());

            Sheet hojaEnvia = wb.getSheet("Envía");
            assertNotNull(hojaEnvia);
            Row cabEnvio = hojaEnvia.getRow(0);
            assertEquals(14, cabEnvio.getLastCellNum());
            assertEquals("FECHA", cabEnvio.getCell(0).getStringCellValue());
            assertEquals("CÉDULA DESTINATARIO", cabEnvio.getCell(6).getStringCellValue());
            assertEquals("OBSERVACIONES", cabEnvio.getCell(13).getStringCellValue());

            Row opRow = hojaEnvia.getRow(1);
            assertEquals("2026-12-04", opRow.getCell(0).getStringCellValue());
            assertEquals("ENV-10452001", opRow.getCell(1).getStringCellValue());
            assertEquals("1144012345", opRow.getCell(6).getStringCellValue());
            assertEquals("3105551234", opRow.getCell(7).getStringCellValue());
            assertEquals("Camiseta x2; Bufanda x1; Gorra x3", opRow.getCell(8).getStringCellValue());
            assertEquals("Talla M | Color negro", opRow.getCell(9).getStringCellValue());
            assertEquals(2.5, opRow.getCell(10).getNumericCellValue());
            assertEquals(15000.0, opRow.getCell(11).getNumericCellValue());

            Sheet hojaMl = wb.getSheet("Mercado Libre");
            assertNotNull(hojaMl);
            Row cabMl = hojaMl.getRow(0);
            assertEquals(12, cabMl.getLastCellNum());
            assertEquals("FECHA", cabMl.getCell(0).getStringCellValue());
            assertEquals("ESTADO", cabMl.getCell(10).getStringCellValue());
            assertEquals("OBSERVACIONES", cabMl.getCell(11).getStringCellValue());

            Row recRow = hojaMl.getRow(1);
            assertEquals("2026-12-04", recRow.getCell(0).getStringCellValue());
            assertEquals("ML-4589120001", recRow.getCell(1).getStringCellValue());
            assertEquals("Tienda Tech Colombia", recRow.getCell(4).getStringCellValue());
            assertEquals("Ana Gómez Salazar", recRow.getCell(5).getStringCellValue());
            assertEquals("1144098712", recRow.getCell(6).getStringCellValue());
            assertEquals("3001112233", recRow.getCell(7).getStringCellValue());
            assertEquals("", recRow.getCell(8).getStringCellValue());
            assertEquals("", recRow.getCell(9).getStringCellValue());
            assertEquals(Operacion.REGISTRADO, recRow.getCell(10).getStringCellValue());
        }
    }

    @Test
    void trasEditarPaqueteSeReflejanLosDatosNuevosEnLaHojaCorrecta() throws Exception {
        RegistroReporte actualizado = new RegistroReporte(
                20, "CRD-884120001", Operacion.ENVIO, 3, "Coordinadora", "Operador Uno",
                "Ana Gómez Salazar", "Luis Martínez Castillo", "1107456789", "3120001122",
                "Taladro Pro x2", "Incluye estuche metálico",
                new BigDecimal("4.00"), new BigDecimal("21000"), Operacion.REGISTRADO,
                LocalDate.of(2026, 12, 4), LocalTime.of(14, 0),
                null, null, null, null, null
        );

        try (Workbook wb = ExportadorExcel.construirWorkbookDesdeRegistros(List.of(actualizado))) {
            Sheet hoja = wb.getSheet("Coordinadora");
            assertNotNull(hoja);
            Row fila = hoja.getRow(1);
            assertEquals("Taladro Pro x2", fila.getCell(8).getStringCellValue());
            assertEquals("Incluye estuche metálico", fila.getCell(9).getStringCellValue());
        }
    }

    @Test
    void obtenerNombreHojaUnicoSanitizaRecortaYEvitaDuplicados() {
        Set<String> usados = new HashSet<>();
        String n1 = ExportadorExcel.obtenerNombreHojaUnico("Envía: Nacional/Express?*[2026]", usados);
        String n2 = ExportadorExcel.obtenerNombreHojaUnico("Envía: Nacional/Express?*[2026]", usados);

        assertTrue(n1.length() <= 31);
        assertTrue(n2.length() <= 31);
        assertFalse(n1.matches(".*[:\\\\/?*\\[\\]].*"));
        assertNotEquals(n1.toLowerCase(), n2.toLowerCase());
    }

    @Test
    void truncarCeldaRespetaLimite32000Caracteres() {
        String largo = "A".repeat(35_000);
        String truncado = ExportadorExcel.truncarCelda(largo);
        assertEquals(ExportadorExcel.LIMITE_CARACTERES_CELDA, truncado.length());
    }

    @Test
    void resolverRutaArchivoExcelSiempreTerminaEnNombreOficial() {
        java.nio.file.Path ruta = ExportadorExcel.resolverRutaArchivoExcel();
        assertNotNull(ruta);
        assertEquals(ExportadorExcel.NOMBRE_ARCHIVO, ruta.getFileName().toString());
    }

    @Test
    void tildesYEneSeConservanEnHojasYContenidoExcel() throws Exception {
        Set<String> usados = new HashSet<>();
        String hoja = ExportadorExcel.obtenerNombreHojaUnico("Envía Express Ñandú", usados);
        assertEquals("Envía Express Ñandú", hoja);

        RegistroReporte reg = new RegistroReporte(
                30, "ENV-10452099", Operacion.ENVIO, 9, "Envía Express Ñandú", "Andrés Muñoz",
                "Peña & Cía", "Sofía Núñez Cardona", "1144223344", "3101112233",
                "Piñata temática x2", "Diseño pequeño con moño",
                new BigDecimal("1.50"), new BigDecimal("12900"), Operacion.REGISTRADO,
                LocalDate.of(2026, 12, 4), LocalTime.of(9, 15),
                null, null, null, null, "Entrega rápida en cañaverales"
        );

        try (Workbook wb = ExportadorExcel.construirWorkbookDesdeRegistros(List.of(reg))) {
            Sheet sh = wb.getSheet("Envía Express Ñandú");
            assertNotNull(sh);
            Row row = sh.getRow(1);
            assertEquals("Peña & Cía", row.getCell(4).getStringCellValue());
            assertEquals("Sofía Núñez Cardona", row.getCell(5).getStringCellValue());
            assertEquals("Piñata temática x2", row.getCell(8).getStringCellValue());
            assertEquals("Diseño pequeño con moño", row.getCell(9).getStringCellValue());
        }
    }
}
