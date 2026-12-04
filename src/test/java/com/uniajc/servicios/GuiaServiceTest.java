package com.uniajc.servicios;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GuiaServiceTest {

    @Test
    void construirYValidarNormalizaMinusculasYEspacios() {
        assertEquals("ENV-1234567890", GuiaService.construirYValidar("env", "  1234 5678 90 "));
        assertEquals("ML-ABCD1234", GuiaService.construirYValidar("ml", "abcd1234"));
    }

    @Test
    void construirYValidarNoDuplicaPrefijoCuandoSePegaGuiaCompleta() {
        assertEquals("ENV-1234567890", GuiaService.construirYValidar("ENV", "ENV-1234567890"));
        assertEquals("CRD-99887766", GuiaService.construirYValidar("CRD", "crd - 9988 7766"));
        assertEquals("ML-45891203", GuiaService.construirYValidar("ML", "ML-ML-45891203"));
    }

    @Test
    void construirYValidarRechazaEntradasInvalidas() {
        assertThrows(IllegalArgumentException.class, () -> GuiaService.construirYValidar("ENV", ""));
        assertThrows(IllegalArgumentException.class, () -> GuiaService.construirYValidar("ENV", "   "));
        assertThrows(IllegalArgumentException.class, () -> GuiaService.construirYValidar("ENV", "123"));
        assertThrows(IllegalArgumentException.class, () -> GuiaService.construirYValidar("ENV", "A".repeat(31)));
        assertThrows(IllegalArgumentException.class, () -> GuiaService.construirYValidar("ENV", "1234-5678"));
        assertThrows(IllegalArgumentException.class, () -> GuiaService.construirYValidar("ENV", "1234@56"));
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
    void separarNumeroConservaGuiasAntiguasSinRomperlas() {
        assertEquals("1234567890", GuiaService.separarNumero("ENV-1234567890", "ENV"));
        assertEquals("2026-001", GuiaService.separarNumero("ML-2026-001", "ML"));
        assertEquals("OTRO-999", GuiaService.separarNumero("OTRO-999", "ENV"));
    }

    @Test
    void coincideGuiaEncuentraConYSinPrefijo() {
        assertTrue(GuiaService.coincideGuia("ENV-1234567890", "123456"));
        assertTrue(GuiaService.coincideGuia("ENV-1234567890", "ENV-123456"));
        assertTrue(GuiaService.coincideGuia("ENV-1234567890", "env 123456"));
        assertTrue(GuiaService.coincideGuia("ML-2026-001", "2026-001"));
        assertFalse(GuiaService.coincideGuia("ENV-1234567890", "999999"));
    }

    @Test
    void derivarPrefijoPorDefectoRespetaReglasDeNegocio() {
        assertEquals("ML", GuiaService.derivarPrefijoPorDefecto("Mercado Libre"));
        assertEquals("ENV", GuiaService.derivarPrefijoPorDefecto("Envía"));
        assertEquals("CRD", GuiaService.derivarPrefijoPorDefecto("Coordinadora"));
        assertEquals("SER", GuiaService.derivarPrefijoPorDefecto("Servientrega"));
    }
}
