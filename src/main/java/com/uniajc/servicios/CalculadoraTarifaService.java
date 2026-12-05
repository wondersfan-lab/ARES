package com.uniajc.servicios;

import com.uniajc.modelo.Tarifa;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class CalculadoraTarifaService {

    public static final BigDecimal FACTOR_VOLUMETRICO_DEFAULT = new BigDecimal("5000");
    public static final BigDecimal BLOQUE_PESO_KG = new BigDecimal("0.5");
    public static final BigDecimal SEGURO_MANEJO = new BigDecimal("2500");
    public static final BigDecimal DIMENSION_MAXIMA_CM = new BigDecimal("300");

    public static final String MSG_SIN_TARIFA = "Esta transportadora no tiene tarifa para ese peso";
    public static final String MSG_DIMENSIONES_OBLIGATORIAS = "Las dimensiones (largo, ancho y alto en cm) son obligatorias.";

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

    public BigDecimal calcularPesoVolumetrico(BigDecimal largoCm, BigDecimal anchoCm, BigDecimal altoCm) {
        if (largoCm == null || anchoCm == null || altoCm == null) {
            throw new IllegalArgumentException(MSG_DIMENSIONES_OBLIGATORIAS);
        }
        if (largoCm.compareTo(BigDecimal.ZERO) <= 0
                || anchoCm.compareTo(BigDecimal.ZERO) <= 0
                || altoCm.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Las dimensiones deben ser mayores que 0 cm.");
        }
        if (largoCm.compareTo(DIMENSION_MAXIMA_CM) > 0
                || anchoCm.compareTo(DIMENSION_MAXIMA_CM) > 0
                || altoCm.compareTo(DIMENSION_MAXIMA_CM) > 0) {
            throw new IllegalArgumentException("Cada dimensión no puede superar los 300 cm.");
        }
        BigDecimal volumen = largoCm.multiply(anchoCm).multiply(altoCm);
        return limpiarEscala(volumen.divide(factorVolumetrico, 4, RoundingMode.HALF_UP));
    }

    public BigDecimal redondearABloqueComercial(BigDecimal pesoKg) {
        if (pesoKg == null || pesoKg.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(ParserPeso.MSG_MINIMO);
        }
        BigDecimal cantidadBloques = pesoKg.divide(bloquePesoKg, 0, RoundingMode.CEILING);
        return limpiarEscala(cantidadBloques.multiply(bloquePesoKg));
    }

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

        if (pesoFacturable.compareTo(ParserPeso.PESO_MAXIMO_KG_DEFAULT) > 0) {
            throw new IllegalArgumentException("El peso facturable excede el límite de "
                    + ParserPeso.formatearKg(ParserPeso.PESO_MAXIMO_KG_DEFAULT) + " kg");
        }

        Tarifa tarifaFinal = buscarTarifaEnLista(tarifasTransportadora, pesoFacturable);
        if (tarifaFinal == null) {
            throw new IllegalArgumentException(MSG_SIN_TARIFA);
        }

        BigDecimal flete = tarifaFinal.getValor().setScale(0, RoundingMode.HALF_UP);
        BigDecimal seguro = seguroManejo.setScale(0, RoundingMode.HALF_UP);
        BigDecimal total = flete.add(seguro).setScale(0, RoundingMode.HALF_UP);

        return new ResultadoCalculoTarifa(
                limpiarEscala(pesoRealKg),
                pesoVol,
                pesoFacturable,
                flete,
                seguro,
                total,
                tarifaFinal
        );
    }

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
