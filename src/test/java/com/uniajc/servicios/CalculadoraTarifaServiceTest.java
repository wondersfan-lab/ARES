package com.uniajc.servicios;

import com.uniajc.modelo.Tarifa;
import com.uniajc.servicios.CalculadoraTarifaService.ResultadoCalculoTarifa;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CalculadoraTarifaServiceTest {

    private CalculadoraTarifaService service;
    private List<Tarifa> tarifasDemo;

    @BeforeEach
    void setUp() {
        service = new CalculadoraTarifaService();
        tarifasDemo = Arrays.asList(
                new Tarifa(1, 2, new BigDecimal("0"), new BigDecimal("1"), new BigDecimal("8000")),
                new Tarifa(2, 2, new BigDecimal("1"), new BigDecimal("5"), new BigDecimal("9750")),
                new Tarifa(3, 2, new BigDecimal("5"), new BigDecimal("10"), new BigDecimal("18000"))
        );
    }

    @Test
    void debeRedondearHaciaArribaAlSiguienteBloqueComercial() {
        assertEquals(new BigDecimal("1.5"), service.redondearABloqueComercial(new BigDecimal("1.2")));
        assertEquals(new BigDecimal("0.5"), service.redondearABloqueComercial(new BigDecimal("0.3")));
        assertEquals(new BigDecimal("1.5"), service.redondearABloqueComercial(new BigDecimal("1.5")));
    }

    @Test
    void pesoVolumetricoMayorQueElRealDebeGanar() {
        // Caja 30 x 30 x 20 cm = 18.000 cm³ / 5000 = 3,6 kg -> redondeado a bloque 4,0 kg (> 1,2 kg real)
        ResultadoCalculoTarifa res = service.calcular(
                new BigDecimal("1.2"),
                new BigDecimal("30"),
                new BigDecimal("30"),
                new BigDecimal("20"),
                tarifasDemo
        );

        assertEquals(new BigDecimal("3.6"), res.getPesoVolumetricoKg());
        assertEquals(new BigDecimal("4"), res.getPesoFacturableKg());
        assertEquals(new BigDecimal("9750"), res.getValorFlete());
        assertEquals(new BigDecimal("2500"), res.getValorSeguro());
        assertEquals(new BigDecimal("12250"), res.getCostoTotal());
    }

    @Test
    void dimensionesVaciasDebenUsarSoloPesoRealEIncluirSeguroEnTotal() {
        ResultadoCalculoTarifa res = service.calcular(
                new BigDecimal("1.2"),
                null, null, null,
                tarifasDemo
        );

        assertEquals(BigDecimal.ZERO, res.getPesoVolumetricoKg());
        assertEquals(new BigDecimal("1.5"), res.getPesoFacturableKg());
        assertEquals(new BigDecimal("9750"), res.getValorFlete());
        assertEquals(new BigDecimal("2500"), res.getValorSeguro());
        assertEquals(new BigDecimal("12250"), res.getCostoTotal());
        assertEquals(
                "Peso facturable: 1,5 kg | Flete: $ 9.750 | Seguro: $ 2.500 | Total: $ 12.250",
                CalculadoraTarifaService.formatearResumenDesglose(res)
        );
    }

    @Test
    void sinTarifaParaElPesoDebeLanzarErrorControlado() {
        IllegalArgumentException exFueraDeRango = assertThrows(IllegalArgumentException.class, () ->
                service.calcular(new BigDecimal("15"), null, null, null, tarifasDemo)
        );
        assertEquals("Esta transportadora no tiene tarifa para ese peso", exFueraDeRango.getMessage());

        IllegalArgumentException exListaVacia = assertThrows(IllegalArgumentException.class, () ->
                service.calcular(new BigDecimal("1.5"), null, null, null, Collections.emptyList())
        );
        assertEquals("Esta transportadora no tiene tarifa para ese peso", exListaVacia.getMessage());
    }

    @Test
    void debeFormatearDineroConSeparadorDeMilesEsCo() {
        assertEquals("$ 25.250", CalculadoraTarifaService.formatearDinero(new BigDecimal("25250")));
        assertEquals("$ 9.750", CalculadoraTarifaService.formatearDinero(new BigDecimal("9750")));
        assertEquals("$ 2.500", CalculadoraTarifaService.formatearDinero(new BigDecimal("2500")));
        assertEquals("$ 12.250", CalculadoraTarifaService.formatearDinero(new BigDecimal("12250")));
    }
}
