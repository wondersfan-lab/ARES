package com.uniajc.servicios;

import com.uniajc.modelo.Operacion;
import com.uniajc.modelo.Paquete;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class PaqueteService {

    public static final String PRODUCTO_SIN_ESPECIFICAR = "Sin especificar";
    public static final String MSG_UNA_GUIA_UN_PAQUETE =
            "Cada guía tiene un solo paquete. Si hay más paquetes, registra otra guía.";

    public static final int MAX_NOMBRE_PRODUCTO = 100;
    public static final int MAX_NOMBRE_PERSONA = 100;
    public static final int MIN_CEDULA = 5;
    public static final int MAX_CEDULA = 20;
    public static final int MIN_DIGITOS_TELEFONO = 7;
    public static final int MAX_DIGITOS_TELEFONO = 15;
    public static final int MAX_TELEFONO_GUARDADO = 20;

    private PaqueteService() {}

    public static String normalizarCedula(String cedula) {
        if (cedula == null) {
            return "";
        }
        return cedula.trim()
                .replace(".", "")
                .replace("-", "")
                .replaceAll("\\s+", "")
                .toUpperCase(Locale.ROOT);
    }

    public static String validarCedulaObligatoria(String cedula) {
        String norm = normalizarCedula(cedula);
        if (norm.isEmpty()) {
            throw new IllegalArgumentException("La cédula es obligatoria.");
        }
        if (!norm.matches("^[A-Z0-9]+$")) {
            throw new IllegalArgumentException("La cédula solo debe contener letras y números.");
        }
        if (norm.length() < MIN_CEDULA || norm.length() > MAX_CEDULA) {
            throw new IllegalArgumentException("La cédula debe tener entre " + MIN_CEDULA + " y " + MAX_CEDULA + " caracteres.");
        }
        return norm;
    }

    public static String validarTelefonoObligatorio(String telefono) {
        String limpio = telefono != null ? telefono.trim() : "";
        if (limpio.isEmpty()) {
            throw new IllegalArgumentException("El teléfono del destinatario es obligatorio.");
        }
        return validarFormatoTelefono(limpio);
    }

    public static String validarTelefonoOpcional(String telefono) {
        String limpio = telefono != null ? telefono.trim() : "";
        if (limpio.isEmpty()) {
            return null;
        }
        return validarFormatoTelefono(limpio);
    }

    private static String validarFormatoTelefono(String limpio) {
        if (limpio.length() > MAX_TELEFONO_GUARDADO) {
            throw new IllegalArgumentException("El teléfono no puede superar los " + MAX_TELEFONO_GUARDADO + " caracteres.");
        }
        if (!limpio.matches("^[0-9+\\-\\s]+$")) {
            throw new IllegalArgumentException("El teléfono solo puede contener dígitos, espacios, + o guiones.");
        }
        String soloDigitos = limpio.replaceAll("[^0-9]", "");
        if (soloDigitos.length() < MIN_DIGITOS_TELEFONO || soloDigitos.length() > MAX_DIGITOS_TELEFONO) {
            throw new IllegalArgumentException("El teléfono debe tener entre " + MIN_DIGITOS_TELEFONO + " y " + MAX_DIGITOS_TELEFONO + " dígitos.");
        }
        return limpio;
    }

    public static boolean cedulasCoinciden(String cedulaRegistrada, String cedulaReceptor) {
        if (cedulaRegistrada == null || cedulaRegistrada.isBlank()) {
            return true;
        }
        String normReg = normalizarCedula(cedulaRegistrada);
        String normRec = normalizarCedula(cedulaReceptor);
        return !normRec.isEmpty() && normReg.equals(normRec);
    }

    public static String normalizarNombreProducto(String producto, String tipoOperacion) {
        String limpio = producto != null ? producto.trim() : "";
        if (limpio.isEmpty()) {
            if (Operacion.RECEPCION.equals(tipoOperacion)) {
                return PRODUCTO_SIN_ESPECIFICAR;
            }
            throw new IllegalArgumentException("El nombre del producto es obligatorio para envíos.");
        }
        if (limpio.length() > MAX_NOMBRE_PRODUCTO) {
            throw new IllegalArgumentException("El nombre del producto no puede superar los " + MAX_NOMBRE_PRODUCTO + " caracteres.");
        }
        return limpio;
    }

    public static int validarCantidad(String textoCantidad) {
        String limpio = textoCantidad != null ? textoCantidad.trim() : "";
        try {
            int cant = Integer.parseInt(limpio);
            if (cant < 1) {
                throw new NumberFormatException();
            }
            return cant;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("La cantidad debe ser un número entero mayor o igual a 1.");
        }
    }

    public static void validarUnaGuiaUnPaquete(int idOperacionDestino,
                                               Integer idPaqueteActual,
                                               Integer idOperacionOriginal,
                                               List<Paquete> paquetesExistentes) {
        // Si se edita un paquete sin cambiar de guía, se toleran datos antiguos con varios paquetes en esa guía.
        if (idPaqueteActual != null && idOperacionOriginal != null && idOperacionDestino == idOperacionOriginal) {
            return;
        }
        if (paquetesExistentes == null) {
            return;
        }
        for (Paquete p : paquetesExistentes) {
            if (p == null) {
                continue;
            }
            if (idPaqueteActual != null && p.getId() == idPaqueteActual) {
                continue;
            }
            if (p.getIdOperacion() == idOperacionDestino) {
                throw new IllegalStateException(MSG_UNA_GUIA_UN_PAQUETE);
            }
        }
    }

    public static List<Operacion> guiasDisponiblesParaReasignar(String tipoOperacion,
                                                                Integer idOperacionActual,
                                                                List<Operacion> todasOperaciones,
                                                                List<Paquete> todosPaquetes) {
        Set<Integer> operacionesConPaquete = new HashSet<>();
        if (todosPaquetes != null) {
            for (Paquete p : todosPaquetes) {
                if (p != null) {
                    operacionesConPaquete.add(p.getIdOperacion());
                }
            }
        }
        List<Operacion> resultado = new ArrayList<>();
        if (todasOperaciones == null) {
            return resultado;
        }
        for (Operacion op : todasOperaciones) {
            if (op == null || !tipoOperacion.equals(op.getTipo())) {
                continue;
            }
            boolean esActual = idOperacionActual != null && op.getId() == idOperacionActual;
            if (esActual || !operacionesConPaquete.contains(op.getId())) {
                resultado.add(op);
            }
        }
        return resultado;
    }

    public static boolean coincidePersonaOCedula(String busqueda, String tipoTab, Operacion op) {
        if (busqueda == null || busqueda.isBlank()) {
            return true;
        }
        if (op == null) {
            return false;
        }
        String normBusq = normalizarTexto(busqueda);
        if (normBusq.isEmpty()) {
            return true;
        }
        String[] palabras = normBusq.split("\\s+");

        if (Operacion.ENVIO.equals(tipoTab)) {
            String textoPersonas = normalizarTexto(op.getRemitente()) + " " + normalizarTexto(op.getDestinatario());
            return todasLasPalabrasPresentes(textoPersonas, palabras);
        }

        // RECEPCION: busca por nombre completo del destinatario (palabras en cualquier orden) o por cédula
        String textoDest = normalizarTexto(op.getDestinatario());
        if (todasLasPalabrasPresentes(textoDest, palabras)) {
            return true;
        }
        String cedulaBusq = normalizarCedula(busqueda);
        if (!cedulaBusq.isEmpty()) {
            String cedDest = normalizarCedula(op.getDocumentoDestinatario());
            String cedRec = normalizarCedula(op.getDocumentoReceptor());
            if ((!cedDest.isEmpty() && cedDest.contains(cedulaBusq))
                    || (!cedRec.isEmpty() && cedRec.contains(cedulaBusq))) {
                return true;
            }
        }
        return false;
    }

    private static boolean todasLasPalabrasPresentes(String textoObjetivo, String[] palabras) {
        if (textoObjetivo == null || textoObjetivo.isBlank()) {
            return false;
        }
        for (String palabra : palabras) {
            if (!palabra.isEmpty() && !textoObjetivo.contains(palabra)) {
                return false;
            }
        }
        return true;
    }

    public static String normalizarTexto(String texto) {
        if (texto == null || texto.isBlank()) {
            return "";
        }
        String sinTildes = Normalizer.normalize(texto.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return sinTildes.toLowerCase(Locale.ROOT);
    }
}
