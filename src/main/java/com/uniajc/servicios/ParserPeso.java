package com.uniajc.servicios;

import javafx.scene.control.TextFormatter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ParserPeso {

    public static final BigDecimal PESO_MINIMO_KG = new BigDecimal("0.1");
    public static final BigDecimal PESO_MAXIMO_KG_DEFAULT = new BigDecimal("50");

    public static final String MSG_VACIO = "Escribe el peso";
    public static final String MSG_INVALIDO = "Peso inválido: usa números, por ejemplo 1,5";
    public static final String MSG_MINIMO = "El peso mínimo es 0,1 kg";

    private static final Pattern PATRON_ENTRADA = Pattern.compile("^\\s*([+-]?[0-9.,]+)\\s*([a-zA-Z]*)\\s*$");
    private static final Pattern PATRON_EDICION = Pattern.compile("^\\s*\\d*([.,]\\d{0,2})?\\s*([kK]?[gG]?|[gG])?\\s*$");

    private ParserPeso() {}

    public static BigDecimal parsearKg(String texto) {
        return parsearKg(texto, PESO_MAXIMO_KG_DEFAULT);
    }

    public static BigDecimal parsearKg(String texto, BigDecimal pesoMaximoKg) {
        if (texto == null || texto.isBlank()) {
            throw new IllegalArgumentException(MSG_VACIO);
        }

        Matcher matcher = PATRON_ENTRADA.matcher(texto);
        if (!matcher.matches()) {
            throw new IllegalArgumentException(MSG_INVALIDO);
        }

        String parteNumerica = matcher.group(1);
        String unidad = matcher.group(2) != null ? matcher.group(2).trim().toLowerCase(Locale.ROOT) : "";

        int conteoSeparadores = 0;
        for (int i = 0; i < parteNumerica.length(); i++) {
            char c = parteNumerica.charAt(i);
            if (c == ',' || c == '.') {
                conteoSeparadores++;
            }
        }
        if (conteoSeparadores > 1) {
            throw new IllegalArgumentException(MSG_INVALIDO);
        }

        boolean enGramos = false;
        if (!unidad.isEmpty()) {
            if ("kg".equals(unidad)) {
                enGramos = false;
            } else if ("g".equals(unidad)) {
                enGramos = true;
            } else {
                throw new IllegalArgumentException(MSG_INVALIDO);
            }
        }

        String numeroNormalizado = parteNumerica.replace(',', '.');
        if (numeroNormalizado.startsWith(".") || numeroNormalizado.endsWith(".")
                || numeroNormalizado.startsWith("-.") || numeroNormalizado.startsWith("+.")) {
            throw new IllegalArgumentException(MSG_INVALIDO);
        }

        BigDecimal valor;
        try {
            valor = new BigDecimal(numeroNormalizado);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(MSG_INVALIDO, e);
        }

        BigDecimal pesoEnKg = enGramos
                ? valor.divide(new BigDecimal("1000"), 4, RoundingMode.HALF_UP)
                : valor;

        if (pesoEnKg.compareTo(PESO_MINIMO_KG) < 0) {
            throw new IllegalArgumentException(MSG_MINIMO);
        }

        BigDecimal max = (pesoMaximoKg != null) ? pesoMaximoKg : PESO_MAXIMO_KG_DEFAULT;
        if (pesoEnKg.compareTo(max) > 0) {
            throw new IllegalArgumentException("El peso máximo es " + formatearKg(max) + " kg");
        }

        return limpiarEscala(pesoEnKg);
    }

    public static String normalizarTexto(String texto) {
        BigDecimal pesoKg = parsearKg(texto);
        return formatearKg(pesoKg);
    }

    public static String formatearKg(BigDecimal pesoKg) {
        if (pesoKg == null) {
            return "";
        }
        DecimalFormatSymbols simbolos = new DecimalFormatSymbols(Locale.of("es", "CO"));
        simbolos.setDecimalSeparator(',');
        DecimalFormat df = new DecimalFormat("0.##", simbolos);
        df.setRoundingMode(RoundingMode.HALF_UP);
        return df.format(pesoKg);
    }

    public static UnaryOperator<TextFormatter.Change> crearFiltroPeso(Consumer<String> onEntradaRechazada) {
        return change -> {
            String nuevoTexto = change.getControlNewText();
            if (nuevoTexto.isEmpty()) {
                return change;
            }
            if (PATRON_EDICION.matcher(nuevoTexto).matches()) {
                return change;
            }
            if (onEntradaRechazada != null) {
                onEntradaRechazada.accept(MSG_INVALIDO);
            }
            return null;
        };
    }

    private static BigDecimal limpiarEscala(BigDecimal valor) {
        BigDecimal limpio = valor.stripTrailingZeros();
        if (limpio.scale() < 0) {
            limpio = limpio.setScale(0, RoundingMode.UNNECESSARY);
        }
        return limpio;
    }
}
