package com.uniajc.servicios;

import com.uniajc.modelo.Operacion;
import com.uniajc.modelo.Paquete;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PaqueteServiceTest {

    @Test
    void normalizacionYValidacionDeCedula() {
        assertEquals("1234567890", PaqueteService.validarCedulaObligatoria("1.234.567.890"));
        assertEquals("1234567890", PaqueteService.validarCedulaObligatoria(" 1234-567 890 "));
        assertEquals("CE123456", PaqueteService.validarCedulaObligatoria("ce 123.456"));

        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarCedulaObligatoria(""));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarCedulaObligatoria("1234"));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarCedulaObligatoria("1".repeat(21)));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarCedulaObligatoria("12345@67"));
    }

    @Test
    void validacionDeTelefono() {
        assertEquals("+57 310-555-1234", PaqueteService.validarTelefonoObligatorio(" +57 310-555-1234 "));
        assertNull(PaqueteService.validarTelefonoOpcional("   "));
        assertEquals("3105551234", PaqueteService.validarTelefonoOpcional("3105551234"));

        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarTelefonoObligatorio(""));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarTelefonoObligatorio("123456"));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarTelefonoObligatorio("1234567890123456"));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarTelefonoObligatorio("310abc1234"));
    }

    @Test
    void verificacionDeCedulaEnEntrega() {
        assertTrue(PaqueteService.cedulasCoinciden("1144098712", "1.144.098.712"));
        assertFalse(PaqueteService.cedulasCoinciden("1144098712", "9999999999"));
        // Recepción antigua sin documento_destinatario omite comparación
        assertTrue(PaqueteService.cedulasCoinciden(null, "12345678"));
        assertTrue(PaqueteService.cedulasCoinciden("   ", "12345678"));
    }

    @Test
    void productoVacioEnRecepcionEsSinEspecificarYEnEnvioSeRechaza() {
        assertEquals("Sin especificar", PaqueteService.normalizarNombreProducto("", Operacion.RECEPCION));
        assertEquals("Sin especificar", PaqueteService.normalizarNombreProducto("   ", Operacion.RECEPCION));
        assertEquals("Caja sellada", PaqueteService.normalizarNombreProducto("  Caja sellada ", Operacion.RECEPCION));

        assertThrows(IllegalArgumentException.class,
                () -> PaqueteService.normalizarNombreProducto("", Operacion.ENVIO));
        assertThrows(IllegalArgumentException.class,
                () -> PaqueteService.normalizarNombreProducto("A".repeat(101), Operacion.ENVIO));
    }

    @Test
    void reglaUnaGuiaUnPaqueteRechazaSegundoYToleraDatosAntiguos() {
        Paquete p1 = new Paquete(1, 100, "Chaqueta", null, 1);
        Paquete p2 = new Paquete(2, 100, "Bufanda", null, 2);
        List<Paquete> existentes = List.of(p1, p2);

        // Intentar agregar o mover otro paquete a la guía 100 se rechaza
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> PaqueteService.validarUnaGuiaUnPaquete(100, null, null, existentes));
        assertEquals(PaqueteService.MSG_UNA_GUIA_UN_PAQUETE, ex.getMessage());

        // Editar el paquete antiguo p1 manteniendo su misma guía 100 se tolera
        assertDoesNotThrow(() -> PaqueteService.validarUnaGuiaUnPaquete(100, 1, 100, existentes));

        // Reasignar a una guía sin paquete (200) se permite
        assertDoesNotThrow(() -> PaqueteService.validarUnaGuiaUnPaquete(200, 1, 100, existentes));
    }

    @Test
    void guiasDisponiblesParaReasignarSoloMismoTipoYSinPaqueteMasActual() {
        Operacion env1 = crearOp(1, Operacion.ENVIO, "ENV-1001", "A", "B", null);
        Operacion env2 = crearOp(2, Operacion.ENVIO, "ENV-1002", "A", "C", null);
        Operacion env3 = crearOp(3, Operacion.ENVIO, "ENV-1003", "A", "D", null);
        Operacion rec1 = crearOp(4, Operacion.RECEPCION, "ML-2001", "ML", "E", "10012345");

        Paquete pEnv1 = new Paquete(10, 1, "Libro", null, 1);
        Paquete pEnv2 = new Paquete(11, 2, "Mouse", null, 1);

        List<Operacion> disponibles = PaqueteService.guiasDisponiblesParaReasignar(
                Operacion.ENVIO, 1, List.of(env1, env2, env3, rec1), List.of(pEnv1, pEnv2));

        assertEquals(2, disponibles.size());
        assertTrue(disponibles.contains(env1)); // actual
        assertTrue(disponibles.contains(env3)); // mismo tipo y sin paquete
        assertFalse(disponibles.contains(env2)); // ya tiene paquete
        assertFalse(disponibles.contains(rec1)); // otro tipo
    }

    @Test
    void busquedaPorNombreCompletoPorPalabrasYPorCedula() {
        Operacion opCarlos = crearOp(1, Operacion.RECEPCION, "ML-1111", "Mercado Libre", "Carlos Andrés Pérez", "1144098712");
        Operacion opJuan = crearOp(2, Operacion.RECEPCION, "ML-2222", "Mercado Libre", "Juan David Pérez", "99887766");
        Operacion opEnvio = crearOp(3, Operacion.ENVIO, "ENV-3333", "María José Gómez", "Sofía Díaz", null);

        // Orden distinto y sin tildes
        assertTrue(PaqueteService.coincidePersonaOCedula("perez carlos", Operacion.RECEPCION, opCarlos));
        assertTrue(PaqueteService.coincidePersonaOCedula("Andres Perez", Operacion.RECEPCION, opCarlos));
        // Diferencia dos personas con el mismo apellido usando el nombre completo
        assertFalse(PaqueteService.coincidePersonaOCedula("Carlos Pérez", Operacion.RECEPCION, opJuan));
        // Búsqueda por cédula con puntos
        assertTrue(PaqueteService.coincidePersonaOCedula("1.144.098", Operacion.RECEPCION, opCarlos));
        // Envíos busca en remitente y destinatario
        assertTrue(PaqueteService.coincidePersonaOCedula("maria gomez", Operacion.ENVIO, opEnvio));
        assertTrue(PaqueteService.coincidePersonaOCedula("diaz sofia", Operacion.ENVIO, opEnvio));
    }

    private static Operacion crearOp(int id, String tipo, String guia, String rem, String dest, String ced) {
        Operacion op = new Operacion();
        op.setId(id);
        op.setTipo(tipo);
        op.setGuia(guia);
        op.setRemitente(rem);
        op.setDestinatario(dest);
        op.setDocumentoDestinatario(ced);
        return op;
    }
}
