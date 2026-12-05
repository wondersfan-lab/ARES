package com.uniajc.servicios;

import java.text.Normalizer;
import java.util.Locale;

public final class GuiaService {

    public static final int MIN_PREFIJO = 2;
    public static final int MAX_PREFIJO = 5;
    public static final int LONGITUD_ENVIA = 8;
    public static final int LONGITUD_COORDINADORA = 9;
    public static final int LONGITUD_MERCADO_LIBRE = 10;
    public static final int MIN_NUMERO_GENERICO = 8;
    public static final int MAX_NUMERO_GENERICO = 12;
    public static final int MAX_GUIA_TOTAL = 50;

    private GuiaService() {}

    public static String normalizarPrefijo(String prefijo) {
        if (prefijo == null) {
            return "";
        }
        String sinTildes = Normalizer.normalize(prefijo.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return sinTildes.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
    }

    public static String validarPrefijo(String prefijo) {
        String normalizado = normalizarPrefijo(prefijo);
        if (normalizado.isEmpty()) {
            throw new IllegalArgumentException("El prefijo de guía es obligatorio.");
        }
        if (!normalizado.matches("^[A-Z]{2,5}$")) {
            throw new IllegalArgumentException("El prefijo de guía debe tener entre 2 y 5 letras mayúsculas (A-Z), sin números ni símbolos.");
        }
        return normalizado;
    }

    public static int longitudEsperadaPorPrefijo(String prefijo) {
        String pref = normalizarPrefijo(prefijo);
        if ("ENV".equals(pref)) {
            return LONGITUD_ENVIA;
        }
        if ("CRD".equals(pref)) {
            return LONGITUD_COORDINADORA;
        }
        if ("ML".equals(pref)) {
            return LONGITUD_MERCADO_LIBRE;
        }
        return -1;
    }

    public static String promptNumeroPorPrefijo(String prefijo) {
        int longitud = longitudEsperadaPorPrefijo(prefijo);
        if (longitud == LONGITUD_ENVIA) {
            return "8 dígitos numéricos (ej. 10452001)";
        }
        if (longitud == LONGITUD_COORDINADORA) {
            return "9 dígitos numéricos (ej. 884120001)";
        }
        if (longitud == LONGITUD_MERCADO_LIBRE) {
            return "10 dígitos numéricos (ej. 4589120001)";
        }
        return "Entre 8 y 12 dígitos numéricos";
    }

    public static String derivarPrefijoPorDefecto(String nombreTransportadora) {
        if (nombreTransportadora == null || nombreTransportadora.isBlank()) {
            return "GUI";
        }
        String sinTildes = Normalizer.normalize(nombreTransportadora.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .toLowerCase(Locale.ROOT);
        if ("mercado libre".equals(sinTildes)) {
            return "ML";
        }
        if ("envia".equals(sinTildes)) {
            return "ENV";
        }
        if ("coordinadora".equals(sinTildes)) {
            return "CRD";
        }
        String soloLetras = sinTildes.replaceAll("[^a-z]", "").toUpperCase(Locale.ROOT);
        if (soloLetras.length() >= 3) {
            return soloLetras.substring(0, 3);
        }
        if (soloLetras.length() == 2) {
            return soloLetras;
        }
        if (soloLetras.length() == 1) {
            return soloLetras + "X";
        }
        return "GUI";
    }

    public static String normalizarNumero(String entrada, String prefijo) {
        if (entrada == null) {
            return "";
        }
        String limpio = entrada.trim().replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
        String pref = normalizarPrefijo(prefijo);
        if (!pref.isEmpty()) {
            String prefConGuion = pref + "-";
            while (limpio.startsWith(prefConGuion)) {
                limpio = limpio.substring(prefConGuion.length());
            }
        }
        return limpio;
    }

    public static String construirYValidar(String prefijo, String numeroEntrada) {
        String pref = validarPrefijo(prefijo);
        if (numeroEntrada == null || numeroEntrada.trim().isEmpty()) {
            throw new IllegalArgumentException("El número de guía del paquete es obligatorio.");
        }
        String numero = normalizarNumero(numeroEntrada, pref);
        if (numero.isEmpty()) {
            throw new IllegalArgumentException("El número de guía del paquete es obligatorio.");
        }
        if (!numero.matches("^[0-9]+$")) {
            throw new IllegalArgumentException("El número de guía solo puede contener dígitos numéricos (0-9), sin letras ni símbolos.");
        }

        int longitudExacta = longitudEsperadaPorPrefijo(pref);
        if (longitudExacta > 0) {
            if (numero.length() != longitudExacta) {
                throw new IllegalArgumentException(
                        "Para " + pref + " el número de guía debe tener exactamente " + longitudExacta
                                + " dígitos (ingresaste " + numero.length() + ").");
            }
        } else {
            if (numero.length() < MIN_NUMERO_GENERICO || numero.length() > MAX_NUMERO_GENERICO) {
                throw new IllegalArgumentException(
                        "El número de guía debe tener entre " + MIN_NUMERO_GENERICO
                                + " y " + MAX_NUMERO_GENERICO + " dígitos.");
            }
        }

        String guiaCompleta = pref + "-" + numero;
        if (guiaCompleta.length() > MAX_GUIA_TOTAL) {
            throw new IllegalArgumentException("La guía completa no puede superar los " + MAX_GUIA_TOTAL + " caracteres.");
        }
        return guiaCompleta;
    }

    public static String separarNumero(String guiaCompleta, String prefijo) {
        if (guiaCompleta == null) {
            return "";
        }
        String g = guiaCompleta.trim();
        String pref = normalizarPrefijo(prefijo);
        if (!pref.isEmpty()) {
            String prefConGuion = pref + "-";
            if (g.toUpperCase(Locale.ROOT).startsWith(prefConGuion)) {
                return g.substring(prefConGuion.length());
            }
        }
        return g;
    }

    public static String extraerSinPrefijo(String guiaCompleta) {
        if (guiaCompleta == null) {
            return "";
        }
        String g = guiaCompleta.trim();
        int idx = g.indexOf('-');
        if (idx > 0 && idx < g.length() - 1) {
            String posiblePrefijo = g.substring(0, idx);
            if (posiblePrefijo.matches("^[A-Za-z]{2,5}$")) {
                return g.substring(idx + 1);
            }
        }
        return g;
    }

    public static boolean coincideGuia(String guiaCompleta, String busqueda) {
        if (busqueda == null || busqueda.isBlank()) {
            return true;
        }
        if (guiaCompleta == null || guiaCompleta.isBlank()) {
            return false;
        }
        String guiaNorm = guiaCompleta.trim().replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
        String busqNorm = busqueda.trim().replaceAll("\\s+", "").toUpperCase(Locale.ROOT);

        if (guiaNorm.contains(busqNorm)) {
            return true;
        }
        String sinPrefijo = extraerSinPrefijo(guiaNorm);
        if (sinPrefijo.contains(busqNorm)) {
            return true;
        }
        String guiaSinGuion = guiaNorm.replace("-", "");
        String busqSinGuion = busqNorm.replace("-", "");
        return !busqSinGuion.isEmpty() && guiaSinGuion.contains(busqSinGuion);
    }
}
