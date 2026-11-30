package com.uniajc.servicios;

import com.uniajc.modelo.Tarifa;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Servicio de dominio para el cálculo de tarifas de envío:
 * - Peso volumétrico = (largo * ancho * alto en cm) / factor (por defecto 5000).
 * - Peso facturable = mayor(pesoReal, pesoVolumetrico) redondeado hacia arriba al siguiente bloque (0,5 kg).
 * - Flete según rango real de Tarifa (pesoFacturable > pesoMin y pesoFacturable <= pesoMax).
 * - Seguro y manejo fijo (2.500 COP) sumado al total.
 */
public class CalculadoraTarifaService {

    /**
     * Factor volumétrico estándar en mensajería (cm³ por kg).
     * Nota: Cada transportadora puede manejar un factor distinto (ej. 4000, 5000 o 6000).
     */
    public static final BigDecimal FACTOR_VOLUMETRICO_DEFAULT = new BigDecimal("5000");

    /** Bloque comercial de redondeo hacia arriba en kilogramos (por defecto 0,5 kg). */
    public static final BigDecimal BLOQUE_PESO_KG = new BigDecimal("0.5");

    /** Valor fijo de seguro y manejo en pesos colombianos (COP). */
    public static final BigDecimal SEGURO_MANEJO = new BigDecimal("2500");

    public static final String MSG_SIN_TARIFA = "Esta transportadora no tiene tarifa para ese peso";

    private final BigDecimal factorVolumetrico;
    private final BigDecimal bloquePesoKg;
    private final BigDecimal seguroManejo;

    public CalculadoraTarifaService() {
        this(FACTOR_VOLUMETRICO_DEFAULT, BLOQUE_PESO_KG, SEGURO_MANEJO);
    }

    public CalculadoraTarifaService(BigDecimal factorVolumetrico, BigDecimal bloquePesoKg, BigDecimal seguroManejo) {
        this.factorVolumetrico = factorVolumetrico != null ? factorVolumetrico : FACTOR_VOLUMETRICO_DEFAULT;
        this.bloquePesoKg = bloquePesoKg != null ? bloquePesoKg : BLOQUE_PESO_KG;
        this.seguroManejo = seguroManejo != null ? seguroManejo : SEGURO_MANEJO;
    }

    public static class ResultadoCalculoTarifa {
        private final BigDecimal pesoRealKg;
        private final BigDecimal pesoVolumetricoKg;
        private final BigDecimal pesoFacturableKg;
        private final BigDecimal valorFlete;
        private final BigDecimal valorSeguro;
        private final BigDecimal costoTotal;
        private final Tarifa tarifaAplicada;

        public ResultadoCalculoTarifa(BigDecimal pesoRealKg,
                                      BigDecimal pesoVolumetricoKg,
                                      BigDecimal pesoFacturableKg,
                                      BigDecimal valorFlete,
                                      BigDecimal valorSeguro,
                                      BigDecimal costoTotal,
                                      Tarifa tarifaAplicada) {
            this.pesoRealKg = pesoRealKg;
            this.pesoVolumetricoKg = pesoVolumetricoKg;
            this.pesoFacturableKg = pesoFacturableKg;
            this.valorFlete = valorFlete;
            this.valorSeguro = valorSeguro;
            this.costoTotal = costoTotal;
            this.tarifaAplicada = tarifaAplicada;
        }

        public BigDecimal getPesoRealKg() { return pesoRealKg; }
        public BigDecimal getPesoVolumetricoKg() { return pesoVolumetricoKg; }
        public BigDecimal getPesoFacturableKg() { return pesoFacturableKg; }
        public BigDecimal getValorFlete() { return valorFlete; }
        public BigDecimal getValorSeguro() { return valorSeguro; }
        public BigDecimal getCostoTotal() { return costoTotal; }
        public Tarifa getTarifaAplicada() { return tarifaAplicada; }
    }

    /**
     * Calcula el peso volumétrico: (largo * ancho * alto) / factor.
     * Si las tres dimensiones son null, devuelve 0 (dimensiones opcionales vacías).
     */
    public BigDecimal calcularPesoVolumetrico(BigDecimal largoCm, BigDecimal anchoCm, BigDecimal altoCm) {
        if (largoCm == null && anchoCm == null && altoCm == null) {
            return BigDecimal.ZERO;
        }
        if (largoCm == null || anchoCm == null || altoCm == null) {
            throw new IllegalArgumentException("Completa largo, ancho y alto en cm o déjalos vacíos");
        }
        if (largoCm.compareTo(BigDecimal.ZERO) <= 0
                || anchoCm.compareTo(BigDecimal.ZERO) <= 0
                || altoCm.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Las dimensiones deben ser mayores que 0 cm");
        }
        BigDecimal volumen = largoCm.multiply(anchoCm).multiply(altoCm);
        return limpiarEscala(volumen.divide(factorVolumetrico, 4, RoundingMode.HALF_UP));
    }

    /**
     * Redondea un peso hacia arriba al siguiente bloque comercial (por defecto 0,5 kg).
     * Ejemplos: 1,2 -> 1,5; 1,5 -> 1,5; 0,3 -> 0,5.
     */
    public BigDecimal redondearABloqueComercial(BigDecimal pesoKg) {
        if (pesoKg == null || pesoKg.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(ParserPeso.MSG_MINIMO);
        }
        BigDecimal cantidadBloques = pesoKg.divide(bloquePesoKg, 0, RoundingMode.CEILING);
        return limpiarEscala(cantidadBloques.multiply(bloquePesoKg));
    }

    /**
     * Calcula el peso facturable como el mayor entre el peso real y el peso volumétrico,
     * redondeado hacia arriba al bloque comercial configurado.
     */
    public BigDecimal calcularPesoFacturable(BigDecimal pesoRealKg,
                                             BigDecimal largoCm,
                                             BigDecimal anchoCm,
                                             BigDecimal altoCm) {
        if (pesoRealKg == null || pesoRealKg.compareTo(ParserPeso.PESO_MINIMO_KG) < 0) {
            throw new IllegalArgumentException(ParserPeso.MSG_MINIMO);
        }
        BigDecimal pesoVolumetrico = calcularPesoVolumetrico(largoCm, anchoCm, altoCm);
        BigDecimal mayor = pesoRealKg.max(pesoVolumetrico);
        return redondearABloqueComercial(mayor);
    }

    /**
     * Busca la tarifa correspondiente al peso facturable usando la misma regla de TarifaDAO:
     * pesoFacturable > pesoMin y pesoFacturable <= pesoMax, ordenada por pesoMin ascendente.
     */
    public Tarifa buscarTarifaEnLista(List<Tarifa> tarifas, BigDecimal pesoFacturableKg) {
        if (tarifas == null || tarifas.isEmpty() || pesoFacturableKg == null) {
            return null;
        }
        return tarifas.stream()
                .filter(t -> t.getPesoMin() != null && t.getPesoMax() != null && t.getValor() != null)
                .filter(t -> pesoFacturableKg.compareTo(t.getPesoMin()) > 0
                        && pesoFacturableKg.compareTo(t.getPesoMax()) <= 0)
                .min(Comparator.comparing(Tarifa::getPesoMin))
                .orElse(null);
    }

    /**
     * Calcula la tarifa completa (peso facturable, flete, seguro y costo total en COP).
     */
    public ResultadoCalculoTarifa calcular(BigDecimal pesoRealKg,
                                           BigDecimal largoCm,
                                           BigDecimal anchoCm,
                                           BigDecimal altoCm,
                                           List<Tarifa> tarifasTransportadora) {
        if (pesoRealKg == null || pesoRealKg.compareTo(ParserPeso.PESO_MINIMO_KG) < 0) {
            throw new IllegalArgumentException(ParserPeso.MSG_MINIMO);
        }
        BigDecimal pesoVol = calcularPesoVolumetrico(largoCm, anchoCm, altoCm);
        BigDecimal pesoFacturable = redondearABloqueComercial(pesoRealKg.max(pesoVol));

        Tarifa tarifa = buscarTarifaEnLista(tarifasTransportadora, pesoFacturable);
        if (tarifa == null) {
            throw new IllegalArgumentException(MSG_SIN_TARIFA);
        }

        BigDecimal flete = tarifa.getValor().setScale(0, RoundingMode.HALF_UP);
        BigDecimal seguro = seguroManejo.setScale(0, RoundingMode.HALF_UP);
        BigDecimal total = flete.add(seguro).setScale(0, RoundingMode.HALF_UP);

        return new ResultadoCalculoTarifa(
                limpiarEscala(pesoRealKg),
                pesoVol,
                pesoFacturable,
                flete,
                seguro,
                total,
                tarifa
        );
    }

    /**
     * Método único para formatear dinero en pesos colombianos (es-CO): "$ 25.250".
     */
    public static String formatearDinero(BigDecimal valor) {
        if (valor == null) {
            return "$ 0";
        }
        BigDecimal redondeado = valor.setScale(0, RoundingMode.HALF_UP);
        DecimalFormatSymbols simbolos = new DecimalFormatSymbols(Locale.of("es", "CO"));
        simbolos.setGroupingSeparator('.');
        simbolos.setDecimalSeparator(',');
        DecimalFormat df = new DecimalFormat("#,##0", simbolos);
        return "$ " + df.format(redondeado);
    }

    /**
     * Genera la línea de desglose para mostrar debajo del costo total:
     * "Peso facturable: 1,5 kg | Flete: $ 9.750 | Seguro: $ 2.500 | Total: $ 12.250"
     */
    public static String formatearResumenDesglose(ResultadoCalculoTarifa res) {
        if (res == null) {
            return "";
        }
        return "Peso facturable: " + ParserPeso.formatearKg(res.getPesoFacturableKg()) + " kg"
                + " | Flete: " + formatearDinero(res.getValorFlete())
                + " | Seguro: " + formatearDinero(res.getValorSeguro())
                + " | Total: " + formatearDinero(res.getCostoTotal());
    }

    private static BigDecimal limpiarEscala(BigDecimal valor) {
        BigDecimal limpio = valor.stripTrailingZeros();
        if (limpio.scale() < 0) {
            limpio = limpio.setScale(0, RoundingMode.UNNECESSARY);
        }
        return limpio;
    }
}
