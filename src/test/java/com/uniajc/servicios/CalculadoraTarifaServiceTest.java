package com.uniajc.servicios;

import com.uniajc.modelo.Tarifa;
import com.uniajc.servicios.CalculadoraTarifaService.ResultadoCalculoTarifa;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CalculadoraTarifaServiceTest {

    private CalculadoraTarifaService service;
    private List<Tarifa> tarifasEnvia;
    private List<Tarifa> tarifasCoordinadora;

    @BeforeEach
    void setUp() {
        service = new CalculadoraTarifaService();
        tarifasEnvia = new ArrayList<>();
        tarifasCoordinadora = new ArrayList<>();
        for (int g = 0; g < 50; g++) {
            tarifasEnvia.add(new Tarifa(
                    g + 1, 2,
                    BigDecimal.valueOf(g),
                    BigDecimal.valueOf(g + 1),
                    BigDecimal.valueOf(8000L + g * 2400L)
            ));
            tarifasCoordinadora.add(new Tarifa(
                    100 + g + 1, 3,
                    BigDecimal.valueOf(g),
                    BigDecimal.valueOf(g + 1),
                    BigDecimal.valueOf(8500L + g * 2200L)
            ));
        }
    }

    @Test
    void debeRedondearHaciaArribaAlSiguienteBloqueComercial() {
        assertEquals(new BigDecimal("1.5"), service.redondearABloqueComercial(new BigDecimal("1.2")));
        assertEquals(new BigDecimal("0.5"), service.redondearABloqueComercial(new BigDecimal("0.3")));
        assertEquals(new BigDecimal("1.5"), service.redondearABloqueComercial(new BigDecimal("1.5")));
    }

    @Test
    void debeTenerTarifaConsecutivaYDistintaEntreTransportadorasDe1A50Kg() {
        BigDecimal anteriorEnvia = BigDecimal.ZERO;
        BigDecimal anteriorCoord = BigDecimal.ZERO;

        for (int kg = 1; kg <= 50; kg++) {
            BigDecimal peso = BigDecimal.valueOf(kg);
            BigDecimal totalEnvia = service.calcular(peso, null, null, null, tarifasEnvia).getCostoTotal();
            BigDecimal totalCoord = service.calcular(peso, null, null, null, tarifasCoordinadora).getCostoTotal();

            assertTrue(totalEnvia.compareTo(anteriorEnvia) > 0);
            assertTrue(totalCoord.compareTo(anteriorCoord) > 0);
            assertNotEquals(totalEnvia, totalCoord);
            anteriorEnvia = totalEnvia;
            anteriorCoord = totalCoord;
        }
    }

    @Test
    void pesosConsecutivosComo10Y11ODistintasTransportadorasDanValoresUnicos() {
        ResultadoCalculoTarifa res10 = service.calcular(new BigDecimal("10"), null, null, null, tarifasEnvia);
        ResultadoCalculoTarifa res11 = service.calcular(new BigDecimal("11"), null, null, null, tarifasEnvia);
        ResultadoCalculoTarifa res50 = service.calcular(new BigDecimal("50"), null, null, null, tarifasEnvia);
        ResultadoCalculoTarifa res11Coord = service.calcular(new BigDecimal("11"), null, null, null, tarifasCoordinadora);

        assertEquals(new BigDecimal("32100"), res10.getCostoTotal());
        assertEquals(new BigDecimal("34500"), res11.getCostoTotal());
        assertEquals(new BigDecimal("128100"), res50.getCostoTotal());
        assertEquals(new BigDecimal("33000"), res11Coord.getCostoTotal());
    }

    @Test
    void pesoVolumetricoMayorQueElRealDebeGanar() {
        ResultadoCalculoTarifa res = service.calcular(
                new BigDecimal("1.2"),
                new BigDecimal("30"),
                new BigDecimal("30"),
                new BigDecimal("20"),
                tarifasEnvia
        );

        assertEquals(new BigDecimal("3.6"), res.getPesoVolumetricoKg());
        assertEquals(new BigDecimal("4"), res.getPesoFacturableKg());
        assertEquals(new BigDecimal("15200"), res.getValorFlete());
        assertEquals(new BigDecimal("2500"), res.getValorSeguro());
        assertEquals(new BigDecimal("17700"), res.getCostoTotal());
    }

    @Test
    void dimensionesVaciasDebenUsarSoloPesoRealEIncluirSeguroEnTotal() {
        ResultadoCalculoTarifa res = service.calcular(
                new BigDecimal("1.2"),
                null, null, null,
                tarifasEnvia
        );

        assertEquals(BigDecimal.ZERO, res.getPesoVolumetricoKg());
        assertEquals(new BigDecimal("1.5"), res.getPesoFacturableKg());
        assertEquals(new BigDecimal("10400"), res.getValorFlete());
        assertEquals(new BigDecimal("2500"), res.getValorSeguro());
        assertEquals(new BigDecimal("12900"), res.getCostoTotal());
        assertEquals(
                "Peso facturable: 1,5 kg | Flete: $ 10.400 | Seguro: $ 2.500 | Total: $ 12.900",
                CalculadoraTarifaService.formatearResumenDesglose(res)
        );
    }

    @Test
    void sinTarifaOPesoSuperiorA50DebeLanzarErrorControlado() {
        assertThrows(IllegalArgumentException.class, () ->
                service.calcular(new BigDecimal("51"), null, null, null, tarifasEnvia)
        );

        IllegalArgumentException exListaVacia = assertThrows(IllegalArgumentException.class, () ->
                service.calcular(new BigDecimal("1.5"), null, null, null, Collections.emptyList())
        );
        assertEquals("Esta transportadora no tiene tarifa para ese peso", exListaVacia.getMessage());
    }

    @Test
    void debeFormatearDineroConSeparadorDeMilesEsCo() {
        assertEquals("$ 34.500", CalculadoraTarifaService.formatearDinero(new BigDecimal("34500")));
        assertEquals("$ 12.900", CalculadoraTarifaService.formatearDinero(new BigDecimal("12900")));
        assertEquals("$ 2.500", CalculadoraTarifaService.formatearDinero(new BigDecimal("2500")));
        assertEquals("$ 128.100", CalculadoraTarifaService.formatearDinero(new BigDecimal("128100")));
    }
}
