package com.uniajc.servicios;

import com.uniajc.modelo.Operacion;
import com.uniajc.modelo.Paquete;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PaqueteServiceTest {

    @Test
    void validacionEstrictaDeCedulaSoloDigitos() {
        assertEquals("1144098712", PaqueteService.validarCedulaObligatoria("1144098712"));
        assertEquals("16789234", PaqueteService.validarCedulaObligatoria(" 16789234 "));
        assertEquals("123456", PaqueteService.validarCedulaObligatoria("123456"));

        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarCedulaObligatoria(""));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarCedulaObligatoria("12345"));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarCedulaObligatoria("12345678901"));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarCedulaObligatoria("01234567"));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarCedulaObligatoria("CE123456"));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarCedulaObligatoria("1.144.098.712"));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarCedulaObligatoria("12345@67"));
    }

    @Test
    void cedulaYTelefonoNoSePuedenAsignarAOtraPersona() {
        Operacion opExistente = crearOp(1, Operacion.ENVIO, "ENV-10452001", "Tienda Sol", "Carlos Pérez Gómez", "1144012345");
        opExistente.setTelefonoDestinatario("3126167090");
        List<Operacion> existentes = List.of(opExistente);

        assertDoesNotThrow(() -> PaqueteService.validarCedulaUnicaPorPersona("1144012345", "Carlos Pérez Gómez", null, existentes));
        assertDoesNotThrow(() -> PaqueteService.validarCedulaUnicaPorPersona("1144012345", "carlos perez gomez", null, existentes));
        assertDoesNotThrow(() -> PaqueteService.validarCedulaUnicaPorPersona("1144012345", "Otro Nombre", 1, existentes));
        assertThrows(IllegalArgumentException.class,
                () -> PaqueteService.validarCedulaUnicaPorPersona("1144012345", "Paula Mendoza Ríos", null, existentes));

        assertDoesNotThrow(() -> PaqueteService.validarTelefonoUnicoPorPersona("3126167090", "Carlos Pérez Gómez", null, existentes));
        assertDoesNotThrow(() -> PaqueteService.validarTelefonoUnicoPorPersona("3126167090", "Otro Nombre", 1, existentes));
        assertThrows(IllegalArgumentException.class,
                () -> PaqueteService.validarTelefonoUnicoPorPersona("3126167090", "Paula Mendoza Ríos", null, existentes));
    }

    @Test
    void validacionEstrictaDeTelefonoColombiano() {
        assertEquals("3126167090", PaqueteService.validarTelefonoObligatorio("3126167090"));
        assertEquals("3126167090", PaqueteService.validarTelefonoObligatorio(" 312 616 7090 "));
        assertEquals("6025551234", PaqueteService.validarTelefonoObligatorio("6025551234"));
        assertNull(PaqueteService.validarTelefonoOpcional("   "));
        assertEquals("3105551234", PaqueteService.validarTelefonoOpcional("3105551234"));

        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarTelefonoObligatorio(""));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarTelefonoObligatorio("312616709"));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarTelefonoObligatorio("31261670901"));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarTelefonoObligatorio("312616709A"));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarTelefonoObligatorio("1126167090"));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarTelefonoObligatorio("5126167090"));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarTelefonoObligatorio("+573126167090"));
    }

    @Test
    void validacionDeNombresRemitenteNitLoginYEmail() {
        assertEquals("Sofía Núñez Cardona", PaqueteService.validarNombrePersonaObligatorio("  Sofía   Núñez Cardona ", "destinatario"));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarNombrePersonaObligatorio("", "destinatario"));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarNombrePersonaObligatorio("Ab", "destinatario"));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarNombrePersonaObligatorio("Carlos123", "destinatario"));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarNombrePersonaObligatorio("Carlos@Perez", "destinatario"));

        assertEquals("Tienda La 14", PaqueteService.validarRemitenteObligatorio("Tienda La 14"));
        assertEquals("Peña & Cía", PaqueteService.validarRemitenteObligatorio("Peña & Cía"));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarRemitenteObligatorio(""));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarRemitenteObligatorio("123456"));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarRemitenteObligatorio("Tienda$%"));

        assertNull(PaqueteService.validarNitColombianoOpcional("   "));
        assertEquals("900111222-1", PaqueteService.validarNitColombianoOpcional("900111222-1"));
        assertEquals("800222333", PaqueteService.validarNitColombianoOpcional("800222333"));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarNitColombianoOpcional("90011A222-1"));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarNitColombianoOpcional("12345"));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarNitColombianoOpcional("900111222-12"));

        assertEquals("operador_1", PaqueteService.validarLoginUsuario("operador_1"));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarLoginUsuario("ab"));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarLoginUsuario("operador 1"));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarLoginUsuario("op@1"));

        assertNull(PaqueteService.validarEmailOpcional(""));
        assertEquals("admin@ares.com", PaqueteService.validarEmailOpcional(" admin@ares.com "));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarEmailOpcional("correo-sin-arroba"));
    }

    @Test
    void remitenteYDestinatarioNoPuedenSerLaMismaPersona() {
        assertDoesNotThrow(() -> PaqueteService.validarRemitenteYDestinatarioDistintos("Ana Gómez Salazar", "Luis Martínez Castillo"));
        assertThrows(IllegalArgumentException.class,
                () -> PaqueteService.validarRemitenteYDestinatarioDistintos("Paula Mendoza Ríos", "paula mendoza rios"));
    }

    @Test
    void verificacionDeCedulaEnEntrega() {
        assertTrue(PaqueteService.cedulasCoinciden("1144098712", "1144098712"));
        assertFalse(PaqueteService.cedulasCoinciden("1144098712", "9999999999"));
        assertTrue(PaqueteService.cedulasCoinciden(null, "12345678"));
        assertTrue(PaqueteService.cedulasCoinciden("   ", "12345678"));
    }

    @Test
    void productoYDescripcionObligatoriosEnEnvioYOpcionalesEnRecepcion() {
        assertEquals("Sin especificar", PaqueteService.normalizarNombreProducto("", Operacion.RECEPCION));
        assertEquals("Sin especificar", PaqueteService.normalizarNombreProducto("   ", Operacion.RECEPCION));
        assertEquals("Caja sellada", PaqueteService.normalizarNombreProducto("  Caja sellada ", Operacion.RECEPCION));
        assertNull(PaqueteService.validarDescripcionPaquete("", Operacion.RECEPCION));
        assertEquals("Mercancía frágil", PaqueteService.validarDescripcionPaquete("  Mercancía frágil ", Operacion.RECEPCION));

        assertThrows(IllegalArgumentException.class,
                () -> PaqueteService.normalizarNombreProducto("", Operacion.ENVIO));
        assertThrows(IllegalArgumentException.class,
                () -> PaqueteService.normalizarNombreProducto("A".repeat(101), Operacion.ENVIO));
        assertThrows(IllegalArgumentException.class,
                () -> PaqueteService.validarDescripcionPaquete("", Operacion.ENVIO));
        assertThrows(IllegalArgumentException.class,
                () -> PaqueteService.validarDescripcionPaquete("   ", Operacion.ENVIO));
        assertEquals("Talla M, color azul",
                PaqueteService.validarDescripcionPaquete("Talla M, color azul", Operacion.ENVIO));
    }

    @Test
    void validarCantidadRechazaCeroNegativosExcesoYLetras() {
        assertEquals(1, PaqueteService.validarCantidad("1"));
        assertEquals(999, PaqueteService.validarCantidad("999"));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarCantidad("0"));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarCantidad("-2"));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarCantidad("1000"));
        assertThrows(IllegalArgumentException.class, () -> PaqueteService.validarCantidad("2a"));
    }

    @Test
    void reglaUnaGuiaUnPaqueteRechazaSegundoYToleraMismaGuiaEnEdicion() {
        Paquete p1 = new Paquete(1, 100, "Chaqueta", "Talla L", 1);
        Paquete p2 = new Paquete(2, 100, "Bufanda", "Lana", 2);
        List<Paquete> existentes = List.of(p1, p2);

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> PaqueteService.validarUnaGuiaUnPaquete(100, null, null, existentes));
        assertEquals(PaqueteService.MSG_UNA_GUIA_UN_PAQUETE, ex.getMessage());

        assertDoesNotThrow(() -> PaqueteService.validarUnaGuiaUnPaquete(100, 1, 100, existentes));
        assertDoesNotThrow(() -> PaqueteService.validarUnaGuiaUnPaquete(200, 1, 100, existentes));
    }

    @Test
    void guiasDisponiblesParaReasignarSoloMismoTipoYSinPaqueteMasActual() {
        Operacion env1 = crearOp(1, Operacion.ENVIO, "ENV-10452001", "A", "B", "1144012345");
        Operacion env2 = crearOp(2, Operacion.ENVIO, "ENV-10452002", "A", "C", "1144012346");
        Operacion env3 = crearOp(3, Operacion.ENVIO, "ENV-10452003", "A", "D", "1144012347");
        Operacion rec1 = crearOp(4, Operacion.RECEPCION, "ML-4589120001", "Tienda", "E", "10012345");

        Paquete pEnv1 = new Paquete(10, 1, "Libro", "Tapa dura", 1);
        Paquete pEnv2 = new Paquete(11, 2, "Mouse", "USB", 1);

        List<Operacion> disponibles = PaqueteService.guiasDisponiblesParaReasignar(
                Operacion.ENVIO, 1, List.of(env1, env2, env3, rec1), List.of(pEnv1, pEnv2));

        assertEquals(2, disponibles.size());
        assertTrue(disponibles.contains(env1));
        assertTrue(disponibles.contains(env3));
        assertFalse(disponibles.contains(env2));
        assertFalse(disponibles.contains(rec1));
    }

    @Test
    void busquedaPorNombreCompletoPorPalabrasYPorCedula() {
        Operacion opCarlos = crearOp(1, Operacion.RECEPCION, "ML-4589120001", "Tienda Tech", "Carlos Pérez Gómez", "1144098712");
        Operacion opJuan = crearOp(2, Operacion.RECEPCION, "ML-4589120002", "Tienda Tech", "Juan Pérez Salazar", "99887766");
        Operacion opEnvio = crearOp(3, Operacion.ENVIO, "ENV-10452001", "María Gómez Ortiz", "Sofía Díaz Morales", "1006452310");

        assertTrue(PaqueteService.coincidePersonaOCedula("perez carlos", Operacion.RECEPCION, opCarlos));
        assertTrue(PaqueteService.coincidePersonaOCedula("gomez perez", Operacion.RECEPCION, opCarlos));
        assertFalse(PaqueteService.coincidePersonaOCedula("Carlos Pérez", Operacion.RECEPCION, opJuan));
        assertTrue(PaqueteService.coincidePersonaOCedula("1144098", Operacion.RECEPCION, opCarlos));
        assertTrue(PaqueteService.coincidePersonaOCedula("maria gomez", Operacion.ENVIO, opEnvio));
        assertTrue(PaqueteService.coincidePersonaOCedula("1006452", Operacion.ENVIO, opEnvio));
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
