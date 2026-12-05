package com.uniajc.servicios;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GuiaServiceTest {

    @Test
    void construirYValidarAceptaLongitudesExactasPorTransportadora() {
        assertEquals("ENV-10452001", GuiaService.construirYValidar("env", "  1045 2001 "));
        assertEquals("CRD-884120001", GuiaService.construirYValidar("crd", "884120001"));
        assertEquals("ML-4589120001", GuiaService.construirYValidar("ml", "4589120001"));
        assertEquals("SER-1234567890", GuiaService.construirYValidar("SER", "1234567890"));
    }

    @Test
    void construirYValidarNoDuplicaPrefijoCuandoSePegaGuiaCompleta() {
        assertEquals("ENV-10452001", GuiaService.construirYValidar("ENV", "ENV-10452001"));
        assertEquals("CRD-884120001", GuiaService.construirYValidar("CRD", "crd - 8841 20001"));
        assertEquals("ML-4589120001", GuiaService.construirYValidar("ML", "ML-ML-4589120001"));
    }

    @Test
    void construirYValidarRechazaDigitosDeMasDeMenosYLetras() {
        assertThrows(IllegalArgumentException.class, () -> GuiaService.construirYValidar("ENV", ""));
        assertThrows(IllegalArgumentException.class, () -> GuiaService.construirYValidar("ENV", "   "));
        assertThrows(IllegalArgumentException.class, () -> GuiaService.construirYValidar("ENV", "1045200"));
        assertThrows(IllegalArgumentException.class, () -> GuiaService.construirYValidar("ENV", "104520010"));
        assertThrows(IllegalArgumentException.class, () -> GuiaService.construirYValidar("ENV", "1045200A"));
        assertThrows(IllegalArgumentException.class, () -> GuiaService.construirYValidar("ENV", "1045-2001"));
        assertThrows(IllegalArgumentException.class, () -> GuiaService.construirYValidar("ENV", "1045@200"));

        assertThrows(IllegalArgumentException.class, () -> GuiaService.construirYValidar("CRD", "88412000"));
        assertThrows(IllegalArgumentException.class, () -> GuiaService.construirYValidar("CRD", "8841200010"));
        assertThrows(IllegalArgumentException.class, () -> GuiaService.construirYValidar("CRD", "88412000A"));

        assertThrows(IllegalArgumentException.class, () -> GuiaService.construirYValidar("ML", "458912000"));
        assertThrows(IllegalArgumentException.class, () -> GuiaService.construirYValidar("ML", "45891200010"));
        assertThrows(IllegalArgumentException.class, () -> GuiaService.construirYValidar("ML", "458912000X"));

        assertThrows(IllegalArgumentException.class, () -> GuiaService.construirYValidar("SER", "1234567"));
        assertThrows(IllegalArgumentException.class, () -> GuiaService.construirYValidar("SER", "1234567890123"));
    }

    @Test
    void validarPrefijoAceptaYRechazaCorrectamente() {
        assertEquals("ML", GuiaService.validarPrefijo("ml"));
        assertEquals("ENV", GuiaService.validarPrefijo("  env "));
        assertEquals("SERVI", GuiaService.validarPrefijo("servi"));

        assertThrows(IllegalArgumentException.class, () -> GuiaService.validarPrefijo(""));
        assertThrows(IllegalArgumentException.class, () -> GuiaService.validarPrefijo("A"));
        assertThrows(IllegalArgumentException.class, () -> GuiaService.validarPrefijo("ABCDEF"));
        assertThrows(IllegalArgumentException.class, () -> GuiaService.validarPrefijo("EN1"));
        assertThrows(IllegalArgumentException.class, () -> GuiaService.validarPrefijo("EN-"));
    }

    @Test
    void separarNumeroYCoincideGuiaFuncionanConYSinPrefijo() {
        assertEquals("10452001", GuiaService.separarNumero("ENV-10452001", "ENV"));
        assertEquals("884120001", GuiaService.separarNumero("CRD-884120001", "CRD"));
        assertEquals("4589120001", GuiaService.separarNumero("ML-4589120001", "ML"));

        assertTrue(GuiaService.coincideGuia("ENV-10452001", "104520"));
        assertTrue(GuiaService.coincideGuia("ENV-10452001", "ENV-1045"));
        assertTrue(GuiaService.coincideGuia("ENV-10452001", "env 1045"));
        assertFalse(GuiaService.coincideGuia("ENV-10452001", "999999"));
    }

    @Test
    void derivarPrefijoYLongitudEsperadaPorTransportadora() {
        assertEquals("ML", GuiaService.derivarPrefijoPorDefecto("Mercado Libre"));
        assertEquals("ENV", GuiaService.derivarPrefijoPorDefecto("Envía"));
        assertEquals("CRD", GuiaService.derivarPrefijoPorDefecto("Coordinadora"));
        assertEquals("SER", GuiaService.derivarPrefijoPorDefecto("Servientrega"));

        assertEquals(8, GuiaService.longitudEsperadaPorPrefijo("ENV"));
        assertEquals(9, GuiaService.longitudEsperadaPorPrefijo("CRD"));
        assertEquals(10, GuiaService.longitudEsperadaPorPrefijo("ML"));
        assertEquals(-1, GuiaService.longitudEsperadaPorPrefijo("SER"));
    }
}
