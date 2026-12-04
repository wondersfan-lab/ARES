package com.uniajc.servicios;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class ParserPesoTest {

    @Test
    void debeParsearPesosValidosEnDistintosFormatosYUnidades() {
        assertEquals(new BigDecimal("1.5"), ParserPeso.parsearKg("1,5"));
        assertEquals(new BigDecimal("1.5"), ParserPeso.parsearKg("1.5"));
        assertEquals(new BigDecimal("4"), ParserPeso.parsearKg("4"));
        assertEquals(new BigDecimal("4"), ParserPeso.parsearKg("4 kg"));
        assertEquals(new BigDecimal("1.5"), ParserPeso.parsearKg("1,5KG"));
        assertEquals(new BigDecimal("0.5"), ParserPeso.parsearKg("500 g"));
        assertEquals(new BigDecimal("0.5"), ParserPeso.parsearKg("0,5"));
    }

    @Test
    void debeNormalizarTextoAlFormatoEsCoConComa() {
        assertEquals("1,5", ParserPeso.normalizarTexto("1.5"));
        assertEquals("4", ParserPeso.normalizarTexto("4 kg"));
        assertEquals("0,5", ParserPeso.normalizarTexto("500 g"));
    }

    @Test
    void debeRechazarEntradasInvalidasConMensajesClaros() {
        IllegalArgumentException exVacio = assertThrows(IllegalArgumentException.class,
                () -> ParserPeso.parsearKg(""));
        assertEquals("Escribe el peso", exVacio.getMessage());

        assertThrows(IllegalArgumentException.class, () -> ParserPeso.parsearKg("abc"));
        assertThrows(IllegalArgumentException.class, () -> ParserPeso.parsearKg("1,2,3"));
        assertThrows(IllegalArgumentException.class, () -> ParserPeso.parsearKg("1.500,5"));
        assertThrows(IllegalArgumentException.class, () -> ParserPeso.parsearKg("10 libras"));

        IllegalArgumentException exNegativo = assertThrows(IllegalArgumentException.class,
                () -> ParserPeso.parsearKg("-1"));
        assertEquals("El peso mínimo es 0,1 kg", exNegativo.getMessage());

        IllegalArgumentException exCero = assertThrows(IllegalArgumentException.class,
                () -> ParserPeso.parsearKg("0"));
        assertEquals("El peso mínimo es 0,1 kg", exCero.getMessage());

        IllegalArgumentException exMax = assertThrows(IllegalArgumentException.class,
                () -> ParserPeso.parsearKg("51"));
        assertEquals("El peso máximo es 50 kg", exMax.getMessage());

        // Extremos adicionales (E3): 0,09 kg, 500,01 kg, 1,,5 y solo espacios
        IllegalArgumentException exBajoMin = assertThrows(IllegalArgumentException.class,
                () -> ParserPeso.parsearKg("0,09"));
        assertEquals("El peso mínimo es 0,1 kg", exBajoMin.getMessage());

        assertThrows(IllegalArgumentException.class, () -> ParserPeso.parsearKg("500,01"));
        assertThrows(IllegalArgumentException.class, () -> ParserPeso.parsearKg("1,,5"));
        assertThrows(IllegalArgumentException.class, () -> ParserPeso.parsearKg("   "));
    }
}
