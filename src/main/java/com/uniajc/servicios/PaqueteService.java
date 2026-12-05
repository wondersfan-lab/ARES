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

    public static final int MIN_NOMBRE = 3;
    public static final int MAX_NOMBRE_PRODUCTO = 100;
    public static final int MAX_NOMBRE_PERSONA = 100;
    public static final int MAX_DESCRIPCION = 300;
    public static final int MIN_CEDULA = 6;
    public static final int MAX_CEDULA = 10;
    public static final int LONGITUD_TELEFONO_COLOMBIA = 10;
    public static final int MAX_CANTIDAD = 999;

    private PaqueteService() {}

    public static String normalizarCedula(String cedula) {
        if (cedula == null) {
            return "";
        }
        return cedula.trim().replaceAll("\\s+", "");
    }

    public static String validarNombrePersonaObligatorio(String nombre, String etiqueta) {
        String limpio = nombre != null ? nombre.trim().replaceAll("\\s+", " ") : "";
        if (limpio.isEmpty()) {
            throw new IllegalArgumentException("El campo " + etiqueta + " es obligatorio.");
        }
        if (limpio.length() < MIN_NOMBRE) {
            throw new IllegalArgumentException("El campo " + etiqueta + " debe tener al menos " + MIN_NOMBRE + " letras.");
        }
        if (limpio.length() > MAX_NOMBRE_PERSONA) {
            throw new IllegalArgumentException("El campo " + etiqueta + " no puede superar los " + MAX_NOMBRE_PERSONA + " caracteres.");
        }
        if (!limpio.matches("^[\\p{L}]+(\\s+[\\p{L}]+)*$")) {
            throw new IllegalArgumentException("El campo " + etiqueta + " solo puede contener letras y espacios (sin números ni símbolos).");
        }
        return limpio;
    }

    public static String validarRemitenteObligatorio(String remitente) {
        String limpio = remitente != null ? remitente.trim().replaceAll("\\s+", " ") : "";
        if (limpio.isEmpty()) {
            throw new IllegalArgumentException("El remitente es obligatorio.");
        }
        if (limpio.length() < 2) {
            throw new IllegalArgumentException("El remitente debe tener al menos 2 caracteres.");
        }
        if (limpio.length() > MAX_NOMBRE_PERSONA) {
            throw new IllegalArgumentException("El remitente no puede superar los " + MAX_NOMBRE_PERSONA + " caracteres.");
        }
        if (limpio.matches("^[0-9]+$")) {
            throw new IllegalArgumentException("El remitente no puede contener solo números.");
        }
        if (!limpio.matches("^[\\p{L}0-9\\s.&\\-]+$")) {
            throw new IllegalArgumentException("El remitente contiene caracteres inválidos.");
        }
        return limpio;
    }

    public static String validarCedulaObligatoria(String cedula) {
        String norm = normalizarCedula(cedula);
        if (norm.isEmpty()) {
            throw new IllegalArgumentException("La cédula es obligatoria.");
        }
        if (!norm.matches("^[0-9]+$")) {
            throw new IllegalArgumentException("La cédula solo puede contener números (sin letras, puntos ni símbolos).");
        }
        if (norm.startsWith("0")) {
            throw new IllegalArgumentException("La cédula no puede empezar por cero (0).");
        }
        if (norm.length() < MIN_CEDULA || norm.length() > MAX_CEDULA) {
            throw new IllegalArgumentException(
                    "La cédula debe tener entre " + MIN_CEDULA + " y " + MAX_CEDULA
                            + " dígitos (ingresaste " + norm.length() + ").");
        }
        return norm;
    }

    public static void validarCedulaUnicaPorPersona(String cedula,
                                                    String nombreDestinatario,
                                                    Integer idOperacionEditando,
                                                    List<Operacion> operacionesExistentes) {
        if (operacionesExistentes == null || cedula == null || cedula.isBlank()) {
            return;
        }
        String cedNorm = normalizarCedula(cedula);
        String nomNorm = normalizarTexto(nombreDestinatario);
        for (Operacion op : operacionesExistentes) {
            if (op == null) {
                continue;
            }
            if (idOperacionEditando != null && op.getId() == idOperacionEditando) {
                continue;
            }
            String cedOp = normalizarCedula(op.getDocumentoDestinatario());
            if (!cedOp.isEmpty() && cedOp.equals(cedNorm)) {
                String nomOp = normalizarTexto(op.getDestinatario());
                if (!nomNorm.equals(nomOp)) {
                    throw new IllegalArgumentException(
                            "La cédula " + cedNorm + " ya está registrada a nombre de " + op.getDestinatario() + ".");
                }
            }
        }
    }

    public static void validarTelefonoUnicoPorPersona(String telefono,
                                                      String nombreDestinatario,
                                                      Integer idOperacionEditando,
                                                      List<Operacion> operacionesExistentes) {
        if (operacionesExistentes == null || telefono == null || telefono.isBlank()) {
            return;
        }
        String telNorm = telefono.trim().replaceAll("\\s+", "");
        String nomNorm = normalizarTexto(nombreDestinatario);
        for (Operacion op : operacionesExistentes) {
            if (op == null) {
                continue;
            }
            if (idOperacionEditando != null && op.getId() == idOperacionEditando) {
                continue;
            }
            String telOp = op.getTelefonoDestinatario() != null
                    ? op.getTelefonoDestinatario().trim().replaceAll("\\s+", "") : "";
            if (!telOp.isEmpty() && telOp.equals(telNorm)) {
                String nomOp = normalizarTexto(op.getDestinatario());
                if (!nomNorm.equals(nomOp)) {
                    throw new IllegalArgumentException(
                            "El teléfono " + telNorm + " ya está registrado a nombre de " + op.getDestinatario() + ".");
                }
            }
        }
    }

    public static String validarTelefonoObligatorio(String telefono) {
        String limpio = telefono != null ? telefono.trim() : "";
        if (limpio.isEmpty()) {
            throw new IllegalArgumentException("El teléfono colombiano del destinatario es obligatorio.");
        }
        return validarTelefonoColombiano(limpio);
    }

    public static String validarTelefonoOpcional(String telefono) {
        String limpio = telefono != null ? telefono.trim() : "";
        if (limpio.isEmpty()) {
            return null;
        }
        return validarTelefonoColombiano(limpio);
    }

    public static String validarTelefonoColombiano(String telefono) {
        String limpio = telefono != null ? telefono.trim().replaceAll("\\s+", "") : "";
        if (limpio.isEmpty()) {
            throw new IllegalArgumentException("El teléfono colombiano es obligatorio.");
        }
        if (!limpio.matches("^[0-9]+$")) {
            throw new IllegalArgumentException("El teléfono solo puede contener dígitos numéricos (sin letras ni símbolos).");
        }
        if (limpio.length() != LONGITUD_TELEFONO_COLOMBIA) {
            throw new IllegalArgumentException(
                    "El teléfono colombiano debe tener exactamente " + LONGITUD_TELEFONO_COLOMBIA
                            + " dígitos (ingresaste " + limpio.length() + ").");
        }
        if (!limpio.startsWith("3") && !limpio.startsWith("60")) {
            throw new IllegalArgumentException("El teléfono colombiano debe ser un celular (inicia por 3) o fijo (inicia por 60).");
        }
        return limpio;
    }

    public static String validarNitColombianoOpcional(String nit) {
        String limpio = nit != null ? nit.trim().replaceAll("\\s+", "") : "";
        if (limpio.isEmpty()) {
            return null;
        }
        if (!limpio.matches("^[0-9]{6,12}(-[0-9])?$")) {
            throw new IllegalArgumentException("El NIT debe tener entre 6 y 12 dígitos y dígito de verificación opcional (ej. 900111222-1).");
        }
        return limpio;
    }

    public static String validarLoginUsuario(String login) {
        String limpio = login != null ? login.trim() : "";
        if (limpio.isEmpty()) {
            throw new IllegalArgumentException("El usuario (login) es obligatorio.");
        }
        if (limpio.length() < 3 || limpio.length() > 50) {
            throw new IllegalArgumentException("El usuario (login) debe tener entre 3 y 50 caracteres.");
        }
        if (!limpio.matches("^[a-zA-Z0-9._-]+$")) {
            throw new IllegalArgumentException("El usuario (login) solo puede contener letras, números, punto, guion y guion bajo (sin espacios).");
        }
        return limpio;
    }

    public static String validarEmailOpcional(String email) {
        String limpio = email != null ? email.trim() : "";
        if (limpio.isEmpty()) {
            return null;
        }
        if (limpio.length() > 100) {
            throw new IllegalArgumentException("El correo electrónico no puede superar los 100 caracteres.");
        }
        if (!limpio.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new IllegalArgumentException("Ingrese un correo electrónico válido.");
        }
        return limpio;
    }

    public static void validarRemitenteYDestinatarioDistintos(String remitente, String destinatario) {
        String remNorm = normalizarTexto(remitente);
        String destNorm = normalizarTexto(destinatario);
        if (!remNorm.isEmpty() && remNorm.equals(destNorm)) {
            throw new IllegalArgumentException("El remitente y el destinatario no pueden ser la misma persona.");
        }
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

    public static String validarDescripcionPaquete(String descripcion, String tipoOperacion) {
        String limpio = descripcion != null ? descripcion.trim() : "";
        if (limpio.isEmpty()) {
            if (Operacion.ENVIO.equals(tipoOperacion)) {
                throw new IllegalArgumentException("La descripción del paquete es obligatoria para envíos.");
            }
            return null;
        }
        if (limpio.length() > MAX_DESCRIPCION) {
            throw new IllegalArgumentException("La descripción no puede superar los " + MAX_DESCRIPCION + " caracteres.");
        }
        return limpio;
    }

    public static int validarCantidad(String textoCantidad) {
        String limpio = textoCantidad != null ? textoCantidad.trim() : "";
        if (!limpio.matches("^[0-9]+$")) {
            throw new IllegalArgumentException("La cantidad debe ser un número entero positivo (sin letras ni símbolos).");
        }
        try {
            int cant = Integer.parseInt(limpio);
            if (cant < 1 || cant > MAX_CANTIDAD) {
                throw new IllegalArgumentException("La cantidad debe estar entre 1 y " + MAX_CANTIDAD + ".");
            }
            return cant;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("La cantidad debe estar entre 1 y " + MAX_CANTIDAD + ".");
        }
    }

    public static void validarUnaGuiaUnPaquete(int idOperacionDestino,
                                               Integer idPaqueteActual,
                                               Integer idOperacionOriginal,
                                               List<Paquete> paquetesExistentes) {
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
            if (todasLasPalabrasPresentes(textoPersonas, palabras)) {
                return true;
            }
            String cedulaBusq = normalizarCedula(busqueda);
            if (!cedulaBusq.isEmpty()) {
                String cedDest = normalizarCedula(op.getDocumentoDestinatario());
                if (!cedDest.isEmpty() && cedDest.contains(cedulaBusq)) {
                    return true;
                }
            }
            return false;
        }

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
