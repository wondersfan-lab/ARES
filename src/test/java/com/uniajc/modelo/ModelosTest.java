package com.uniajc.modelo;

import com.uniajc.dao.UsuarioDAO;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModelosTest {

    @Nested
    class PersonaTest {

        @Test
        void constructorGuardaLosDatosHeredados() {
            Persona persona = new Persona(4, "Ana Torres", "3001234567", "ana@example.com") {};

            assertAll(
                    () -> assertEquals(4, persona.getId()),
                    () -> assertEquals("Ana Torres", persona.getNombre()),
                    () -> assertEquals("3001234567", persona.getTelefono()),
                    () -> assertEquals("ana@example.com", persona.getEmail()));
        }

        @Test
        void settersActualizanLosDatosHeredados() {
            Persona persona = new Persona() {};

            persona.setId(8);
            persona.setNombre("Luis Pérez");
            persona.setTelefono("3109876543");
            persona.setEmail("luis@example.com");

            assertAll(
                    () -> assertEquals(8, persona.getId()),
                    () -> assertEquals("Luis Pérez", persona.getNombre()),
                    () -> assertEquals("3109876543", persona.getTelefono()),
                    () -> assertEquals("luis@example.com", persona.getEmail()));
        }
    }

    @Nested
    class OperacionTest {

        @Test
        void constructorCompletoGuardaTodosLosDatos() {
            LocalDate fecha = LocalDate.of(2026, 5, 12);
            LocalTime hora = LocalTime.of(14, 30, 15);
            BigDecimal peso = new BigDecimal("2.50");
            BigDecimal costo = new BigDecimal("18000.00");
            Operacion operacion = new Operacion(
                    1, 2, 3, Operacion.ENVIO, "ENV-2026-001", fecha, hora,
                    Operacion.REGISTRADO, "Ana", "Luis", peso, costo, "Frágil");

            assertAll(
                    () -> assertEquals(1, operacion.getId()),
                    () -> assertEquals(2, operacion.getIdTransportadora()),
                    () -> assertEquals(3, operacion.getIdUsuario()),
                    () -> assertEquals(Operacion.ENVIO, operacion.getTipo()),
                    () -> assertEquals("ENV-2026-001", operacion.getGuia()),
                    () -> assertEquals(fecha, operacion.getFecha()),
                    () -> assertEquals(hora, operacion.getHora()),
                    () -> assertEquals(Operacion.REGISTRADO, operacion.getEstado()),
                    () -> assertEquals("Ana", operacion.getRemitente()),
                    () -> assertEquals("Luis", operacion.getDestinatario()),
                    () -> assertEquals(peso, operacion.getPeso()),
                    () -> assertEquals(costo, operacion.getCosto()),
                    () -> assertEquals("Frágil", operacion.getObservaciones()));
        }

        @Test
        void constructorVacioInicializaFechaHoraYEstado() {
            LocalDate fechaAntesDeCrear = LocalDate.now(Operacion.ZONA);
            Operacion operacion = new Operacion();
            LocalDate fechaDespuesDeCrear = LocalDate.now(Operacion.ZONA);

            assertAll(
                    () -> assertEquals(Operacion.REGISTRADO, operacion.getEstado()),
                    () -> assertTrue(operacion.estaActiva()),
                    () -> assertTrue(operacion.puedeCambiarEstado()),
                    () -> assertTrue(
                            operacion.getFecha().equals(fechaAntesDeCrear)
                                    || operacion.getFecha().equals(fechaDespuesDeCrear)),
                    () -> assertNotNull(operacion.getHora()),
                    () -> assertEquals(0, operacion.getHora().getNano()));
        }

        @Test
        void marcarEntregadoRegistraTrazabilidadYBloqueaCambiosPosteriores() {
            Operacion operacion = new Operacion();
            operacion.setTipo(Operacion.RECEPCION);
            operacion.setGuia("ML-2026-001");
            operacion.setDestinatario("Juan Torres");
            operacion.setTelefonoDestinatario("3018893312");

            operacion.marcarEntregado("Juan Torres", "1144123456", 2);

            assertAll(
                    () -> assertEquals(Operacion.ENTREGADO, operacion.getEstado()),
                    () -> assertFalse(operacion.estaActiva()),
                    () -> assertFalse(operacion.puedeCambiarEstado()),
                    () -> assertEquals("Juan Torres", operacion.getNombreReceptor()),
                    () -> assertEquals("1144123456", operacion.getDocumentoReceptor()),
                    () -> assertEquals(2, operacion.getIdUsuarioEntrega()),
                    () -> assertNotNull(operacion.getFechaHoraEntrega()));

            assertThrows(IllegalStateException.class, operacion::cancelar);
            assertThrows(IllegalStateException.class,
                    () -> operacion.marcarEntregado("Otro", "999999", 1));
        }

        @Test
        void operacionCanceladaNoPuedePasarAEntregado() {
            Operacion operacion = new Operacion();
            operacion.cancelar();

            assertEquals(Operacion.CANCELADO, operacion.getEstado());
            assertThrows(IllegalStateException.class,
                    () -> operacion.marcarEntregado("Carlos", "123456", 1));
            assertThrows(IllegalStateException.class, operacion::cancelar);
        }

        @Test
        void toStringIncluyeGuiaYDestinatario() {
            Operacion operacion = new Operacion();
            operacion.setTipo(Operacion.ENVIO);
            operacion.setGuia("ENV-2026-005");
            operacion.setDestinatario("Laura Vega");

            assertEquals("Guía ENV-2026-005 - (Laura Vega)", operacion.toString());
        }
    }

    @Nested
    class TarifaTest {

        @Test
        void constructorCompletoGuardaTodosLosDatosYValidaRango() {
            BigDecimal pesoMin = new BigDecimal("1.00");
            BigDecimal pesoMax = new BigDecimal("5.00");
            BigDecimal valor = new BigDecimal("12000.00");
            Tarifa tarifa = new Tarifa(6, 2, pesoMin, pesoMax, valor);

            assertAll(
                    () -> assertEquals(6, tarifa.getId()),
                    () -> assertEquals(2, tarifa.getIdTransportadora()),
                    () -> assertEquals(pesoMin, tarifa.getPesoMin()),
                    () -> assertEquals(pesoMax, tarifa.getPesoMax()),
                    () -> assertEquals(valor, tarifa.getValor()),
                    () -> assertTrue(tarifa.esRangoValido()),
                    () -> assertFalse(tarifa.aplicaParaPeso(new BigDecimal("1.00"))),
                    () -> assertTrue(tarifa.aplicaParaPeso(new BigDecimal("4.50"))),
                    () -> assertTrue(tarifa.aplicaParaPeso(new BigDecimal("5.00"))));
        }

        @Test
        void detectaSolapamientoEntreRangosDeMismaTransportadora() {
            Tarifa t1 = new Tarifa(1, 2, new BigDecimal("1"), new BigDecimal("5"), new BigDecimal("12000"));
            Tarifa tContigua = new Tarifa(2, 2, new BigDecimal("5"), new BigDecimal("10"), new BigDecimal("18000"));
            Tarifa tSolapada = new Tarifa(3, 2, new BigDecimal("3"), new BigDecimal("8"), new BigDecimal("15000"));
            Tarifa tOtraTrans = new Tarifa(4, 3, new BigDecimal("3"), new BigDecimal("8"), new BigDecimal("15000"));

            assertFalse(t1.seSolapaCon(tContigua));
            assertTrue(t1.seSolapaCon(tSolapada));
            assertFalse(t1.seSolapaCon(tOtraTrans));
        }
    }

    @Nested
    class TransportadoraTest {

        @Test
        void constructorCompletoYComportamientoDeServicio() {
            Transportadora transportadora = new Transportadora(
                    1, "Envía", "800222333-2", "6025550202",
                    "Av. 3N # 45-20", Transportadora.SERVICIO_ENVIO, true);

            assertAll(
                    () -> assertEquals(1, transportadora.getId()),
                    () -> assertEquals("Envía", transportadora.getNombre()),
                    () -> assertTrue(transportadora.soportaEnvios()),
                    () -> assertFalse(transportadora.soportaRecepciones()),
                    () -> assertEquals("Envía", transportadora.toString()));

            transportadora.desactivar();
            assertFalse(transportadora.isActivo());
            assertFalse(transportadora.soportaEnvios());
        }

        @Test
        void constructorVacioUsaServicioAmbosYActivo() {
            Transportadora transportadora = new Transportadora();

            assertAll(
                    () -> assertEquals(Transportadora.SERVICIO_AMBOS, transportadora.getTipoServicio()),
                    () -> assertTrue(transportadora.isActivo()),
                    () -> assertTrue(transportadora.soportaEnvios()),
                    () -> assertTrue(transportadora.soportaRecepciones()));
        }
    }

    @Nested
    class UsuarioTest {

        @Test
        void constructorCompletoRolesYBajaLogica() {
            Usuario usuario = new Usuario(
                    7, "Sofía Gómez", "3004445566", "sofia@example.com",
                    "sgomez", "hash-prueba", Usuario.ADMINISTRADOR, true);

            assertAll(
                    () -> assertEquals(7, usuario.getId()),
                    () -> assertEquals("Sofía Gómez", usuario.getNombre()),
                    () -> assertEquals("sgomez", usuario.getLogin()),
                    () -> assertEquals("hash-prueba", usuario.getContrasenaHash()),
                    () -> assertTrue(usuario.esAdministrador()),
                    () -> assertFalse(usuario.esOperador()),
                    () -> assertTrue(usuario.isActivo()));

            usuario.desactivar();
            assertFalse(usuario.isActivo());
            usuario.activar();
            assertTrue(usuario.isActivo());
        }

        @Test
        void bcryptGeneraYVerificaContrasenaCorrectamente() {
            String hash = UsuarioDAO.generarHash("admin123");

            assertNotEquals("admin123", hash);
            assertTrue(hash.startsWith("$2a$"));
            assertTrue(UsuarioDAO.verificarContrasena("admin123", hash));
            assertFalse(UsuarioDAO.verificarContrasena("claveIncorrecta", hash));
        }

        @Test
        void toStringNoIncluyeLaContrasena() {
            Usuario usuario = new Usuario(
                    2, "Elena Díaz", "3001112233", "elena@example.com",
                    "ediaz", "clave-que-no-debe-aparecer", Usuario.OPERADOR, true);

            String resultado = usuario.toString();

            assertAll(
                    () -> assertTrue(resultado.contains("login='ediaz'")),
                    () -> assertTrue(resultado.contains("rol='OPERADOR'")),
                    () -> assertFalse(resultado.contains("clave-que-no-debe-aparecer")));
        }
    }
}
