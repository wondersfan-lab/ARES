# Proyecto Integrador ARES - Sistema de Gestión Logística

## 1. Introducción
ARES (Automatización de Registro de Envíos) es un software de gestión logística desarrollado en Java 21 con Maven y conectado a Neon PostgreSQL. El sistema implementa una arquitectura modular por capas (MVC + Servicios + DAO), aplicando Programación Orientada a Objetos (POO), validaciones estrictas con pruebas unitarias (JUnit 5) y control de versiones con Git. La interfaz gráfica está construida en JavaFX 21 y Scene Builder.

## 2. Participación y Roles del Equipo

1. **Emmanuel Ortega (Capa Modelo y Base de Datos)**
   Estructuración de la base de datos en Neon PostgreSQL (`esquema ares`) y desarrollo de la Capa Modelo en Java. Unificación de envíos y recepciones en la entidad `Operacion`, aplicación de herencia mediante la clase abstracta `Persona` y su subclase `Usuario`, constructores, encapsulamiento y métodos de dominio.

2. **Adrián Andrade (Capa DAO)**
   Persistencia de datos mediante clases DAO implementando `BaseDAO<T>` con JDBC, sentencias preparadas (`PreparedStatement`), transacciones atómicas y pool de conexiones HikariCP.

3. **Esteban Muñoz (Capa Visual, Servicios y Controladores)**
   Diseño de la interfaz de usuario en JavaFX con FXML y CSS, desarrollo de controladores modulares, servicios de dominio (`GuiaService`, `PaqueteService`, `ExportadorExcel`) y exportación a Excel.

4. **Jhonatan Morales (Pruebas y Testing)**
   Validación funcional de la interfaz, pruebas de conexión y restricciones en PostgreSQL y verificación de pruebas unitarias con JUnit 5.

---

## 3. Diagrama de Clases UML — Capa Modelo (`com.uniajc.modelo`)

```mermaid
classDiagram
    class Persona {
        <<abstract>>
        -int id
        -String nombre
        -String telefono
        -String email
        +getId() int
        +setId(int id) void
        +getNombre() String
        +setNombre(String nombre) void
        +getTelefono() String
        +setTelefono(String telefono) void
        +getEmail() String
        +setEmail(String email) void
    }

    class Usuario {
        +String ADMINISTRADOR
        +String OPERADOR
        -String login
        -String contrasenaHash
        -String rol
        -boolean activo
        +esAdministrador() boolean
        +esOperador() boolean
        +activar() void
        +desactivar() void
    }

    class Transportadora {
        +String SERVICIO_ENVIO
        +String SERVICIO_RECEPCION
        +String SERVICIO_AMBOS
        -int id
        -String nombre
        -String nit
        -String telefonoContacto
        -String direccion
        -String tipoServicio
        -String prefijoGuia
        -boolean activo
        +obtenerPrefijoEfectivo() String
        +soportaEnvios() boolean
        +soportaRecepciones() boolean
        +activar() void
        +desactivar() void
    }

    class Tarifa {
        -int id
        -int idTransportadora
        -BigDecimal pesoMin
        -BigDecimal pesoMax
        -BigDecimal valor
        +esRangoValido() boolean
        +aplicaParaPeso(BigDecimal peso) boolean
        +seSolapaCon(Tarifa otra) boolean
    }

    class Operacion {
        +String ENVIO
        +String RECEPCION
        +String REGISTRADO
        +String ENTREGADO
        +String CANCELADO
        -int id
        -int idTransportadora
        -int idUsuario
        -String tipo
        -String guia
        -LocalDate fecha
        -LocalTime hora
        -String estado
        -String remitente
        -String destinatario
        -String documentoDestinatario
        -String telefonoDestinatario
        -BigDecimal peso
        -BigDecimal costo
        -String observaciones
        -OffsetDateTime fechaHoraEntrega
        -String nombreReceptor
        -String documentoReceptor
        -Integer idUsuarioEntrega
        +esEnvio() boolean
        +esRecepcion() boolean
        +estaActiva() boolean
        +puedeCambiarEstado() boolean
        +marcarEntregado(String nombreReceptor, String documentoReceptor, int idUsuarioEntrega) void
        +cancelar() void
    }

    class Paquete {
        -int id
        -int idOperacion
        -String nombreProducto
        -String descripcion
        -int cantidad
        +esValido() boolean
    }

    Persona <|-- Usuario : extends
    Usuario "1" --> "0..*" Operacion : registra
    Usuario "0..1" --> "0..*" Operacion : entrega
    Transportadora "1" --> "0..*" Operacion : opera
    Transportadora "1" --> "0..*" Tarifa : define
    Operacion "1" --> "0..1" Paquete : contiene
```

---

## 4. Diagrama de Clases UML — Arquitectura por Capas (MVC + Servicios + DAO)

```mermaid
classDiagram
    class BaseDAO~T~ {
        <<interface>>
        +insertar(T entidad) boolean
        +actualizar(T entidad) boolean
        +eliminar(int id) boolean
        +buscarPorId(int id) T
        +listarTodos() List~T~
    }

    class ConexionPostgresDatabase {
        +getConnection() Connection
        +warmUp() void
        +closePool() void
    }

    class UsuarioDAO {
        +autenticar(String login, String password) Usuario
        +cambiarEstadoActivo(int id, boolean activo) boolean
    }

    class TransportadoraDAO {
        +cambiarEstadoActivo(int id, boolean activo) boolean
    }

    class TarifaDAO {
        +listarPorTransportadora(int idTransportadora) List~Tarifa~
    }

    class OperacionDAO {
        +insertarConPaquetes(Operacion op, List~Paquete~ paquetes) boolean
        +registrarEntregaConObservacion(int id, String rec, String doc, int usr, String nota) boolean
        +cancelar(int id) boolean
        +obtenerResumenDashboard() ResumenDashboard
    }

    class PaqueteDAO {
        +listarPorOperacion(int idOperacion) List~Paquete~
    }

    class GuiaService {
        +validarPrefijo(String prefijo) String
        +longitudEsperadaPorPrefijo(String prefijo) int
        +construirYValidar(String prefijo, String numero) String
        +coincideGuia(String guia, String busqueda) boolean
    }

    class PaqueteService {
        +validarNombrePersonaObligatorio(String nombre, String etiqueta) String
        +validarRemitenteObligatorio(String remitente) String
        +validarCedulaObligatoria(String cedula) String
        +validarCedulaUnicaPorPersona(String ced, String dest, Integer idEdit, List~Operacion~ ops) void
        +validarTelefonoObligatorio(String tel) String
        +validarTelefonoUnicoPorPersona(String tel, String dest, Integer idEdit, List~Operacion~ ops) void
        +validarRemitenteYDestinatarioDistintos(String rem, String dest) void
        +normalizarNombreProducto(String prod, String tipo) String
        +validarDescripcionPaquete(String desc, String tipo) String
        +validarUnaGuiaUnPaquete(int idDest, Integer idPaq, Integer idOrig, List~Paquete~ paqs) void
    }

    class CalculadoraTarifaService {
        +calcularPesoVolumetrico(BigDecimal l, BigDecimal a, BigDecimal h) BigDecimal
        +redondearABloqueComercial(BigDecimal pesoKg) BigDecimal
        +calcular(BigDecimal peso, BigDecimal l, BigDecimal a, BigDecimal h, List~Tarifa~ tarifas) ResultadoCalculoTarifa
    }

    class ParserPeso {
        +parsearKg(String entrada) BigDecimal
        +normalizarTexto(String entrada) String
        +formatearKg(BigDecimal peso) String
    }

    class ExportadorExcel {
        +exportarDesdeBaseDeDatos() ResultadoExportacion
        +construirWorkbookDesdeRegistros(List~RegistroReporte~ registros) Workbook
    }

    class PrincipalController
    class DashboardController
    class EnviosController
    class RecepcionController
    class PaquetesController
    class TransportadorasTarifasController
    class UsuariosController
    class LoginController

    BaseDAO <|.. UsuarioDAO
    BaseDAO <|.. TransportadoraDAO
    BaseDAO <|.. TarifaDAO
    BaseDAO <|.. OperacionDAO
    BaseDAO <|.. PaqueteDAO

    UsuarioDAO --> ConexionPostgresDatabase
    TransportadoraDAO --> ConexionPostgresDatabase
    TarifaDAO --> ConexionPostgresDatabase
    OperacionDAO --> ConexionPostgresDatabase
    PaqueteDAO --> ConexionPostgresDatabase
    ExportadorExcel --> ConexionPostgresDatabase

    LoginController --> UsuarioDAO
    PrincipalController --> DashboardController
    PrincipalController --> EnviosController
    PrincipalController --> RecepcionController
    PrincipalController --> PaquetesController
    PrincipalController --> TransportadorasTarifasController
    PrincipalController --> UsuariosController

    DashboardController --> OperacionDAO
    DashboardController --> ExportadorExcel
    EnviosController --> OperacionDAO
    EnviosController --> TarifaDAO
    EnviosController --> CalculadoraTarifaService
    EnviosController --> ParserPeso
    EnviosController --> GuiaService
    EnviosController --> PaqueteService
    RecepcionController --> OperacionDAO
    RecepcionController --> GuiaService
    RecepcionController --> PaqueteService
    PaquetesController --> PaqueteDAO
    PaquetesController --> GuiaService
    PaquetesController --> PaqueteService
    TransportadorasTarifasController --> TransportadoraDAO
    TransportadorasTarifasController --> TarifaDAO
    TransportadorasTarifasController --> GuiaService
    TransportadorasTarifasController --> PaqueteService
    UsuariosController --> UsuarioDAO
    UsuariosController --> PaqueteService
```

---

## 5. Modelo Entidad-Relación (DER) — Esquema `ares` en PostgreSQL

```mermaid
erDiagram
    USUARIO {
        SERIAL id_usuario PK
        VARCHAR_100 nombre
        VARCHAR_20 telefono
        VARCHAR_100 email UK
        VARCHAR_50 usuario UK
        VARCHAR_255 contrasena_hash
        VARCHAR_20 rol "CHECK (ADMINISTRADOR | OPERADOR)"
        BOOLEAN activo
        TIMESTAMPTZ created_at
    }

    TRANSPORTADORA {
        SERIAL id_transportadora PK
        VARCHAR_100 nombre UK
        VARCHAR_30 nit UK
        VARCHAR_20 telefono_contacto
        VARCHAR_150 direccion
        VARCHAR_20 tipo_servicio "CHECK (ENVIO | RECEPCION | AMBOS)"
        VARCHAR_5 prefijo_guia UK "CHECK (^[A-Z]{2,5}$)"
        BOOLEAN activo
        TIMESTAMPTZ created_at
    }

    TARIFA {
        SERIAL id_tarifa PK
        INT id_transportadora FK
        NUMERIC_8_2 peso_min "CHECK (>= 0)"
        NUMERIC_8_2 peso_max "CHECK (> peso_min)"
        NUMERIC_10_2 valor "CHECK (>= 0)"
        TIMESTAMPTZ created_at
    }

    OPERACION {
        SERIAL id_operacion PK
        INT id_transportadora FK "UK(id_transportadora,guia,tipo)"
        INT id_usuario FK
        VARCHAR_20 tipo "UK(id_transportadora,guia,tipo)"
        VARCHAR_50 guia "UK(id_transportadora,guia,tipo)"
        DATE fecha
        TIME_0 hora
        VARCHAR_20 estado "CHECK (REGISTRADO | ENTREGADO | CANCELADO)"
        VARCHAR_100 remitente
        VARCHAR_100 destinatario
        VARCHAR_30 documento_destinatario "CHECK (^[1-9][0-9]{5,9}$)"
        VARCHAR_20 telefono_destinatario "CHECK (^(3[0-9]{9}|60[0-9]{8})$)"
        NUMERIC_8_2 peso "CHECK (> 0)"
        NUMERIC_10_2 costo "CHECK (>= 0)"
        TEXT observaciones
        TIMESTAMPTZ fecha_hora_entrega
        VARCHAR_100 nombre_receptor
        VARCHAR_30 documento_receptor
        INT id_usuario_entrega FK
        TIMESTAMPTZ created_at
    }

    PAQUETE {
        SERIAL id_paquete PK
        INT id_operacion FK "UK (uq_paquete_operacion)"
        VARCHAR_100 nombre_producto
        TEXT descripcion
        INT cantidad "CHECK (> 0)"
        TIMESTAMPTZ created_at
    }

    USUARIO ||--o{ OPERACION : "registra (1:N, RESTRICT)"
    USUARIO |o--o{ OPERACION : "entrega (0..1:N, RESTRICT)"
    TRANSPORTADORA ||--o{ OPERACION : "opera (1:N, RESTRICT)"
    TRANSPORTADORA ||--o{ TARIFA : "define (1:N, RESTRICT)"
    OPERACION ||--o| PAQUETE : "contiene (1:0..1, RESTRICT)"
```

---

## 6. Reglas de Negocio y Validaciones Implementadas

- **Autenticación segura**: contraseñas cifradas con BCrypt (`pgcrypto` + `jBCrypt`) y control de acceso por roles (`ADMINISTRADOR` y `OPERADOR`).
- **Guías con prefijo y longitud exacta (solo dígitos)**:
  - Envía (`ENV-`): **8 dígitos**.
  - Coordinadora (`CRD-`): **9 dígitos**.
  - Mercado Libre (`ML-`): **10 dígitos**.
- **Tarifas y peso facturable (1 a 50 kg)**:
  - Dimensiones obligatorias (`largo`, `ancho`, `alto` en cm, entre `> 0` y `300 cm`).
  - Peso volumétrico = `(largo × ancho × alto) / 5000`.
  - Se toma el mayor entre peso real y peso volumétrico, redondeado al bloque comercial (`0,5 kg`), más seguro fijo de `$ 2.500`.
- **Integridad de datos y unicidad**:
  - Teléfono colombiano obligatorio de **10 dígitos** (`3XXXXXXXXX` o `60XXXXXXXX`), único por persona.
  - Cédula obligatoria de **6 a 10 dígitos numéricos** sin cero inicial, única por persona (no se permite asignar la misma cédula ni el mismo teléfono a dos personas distintas).
  - Remitente y destinatario no pueden ser la misma persona.
  - Relación **1 guía = 1 paquete** (`uq_paquete_operacion`).
  - En Envíos, producto y descripción son obligatorios; en Recepción (Mercado Libre) son opcionales.
- **Reporte Excel (`Registros_ARES.xlsx`)**:
  - Hoja `Resumen` + una hoja por transportadora con `FECHA` en la primera columna.
  - Hojas de Envío (14 columnas, con peso y costo) diferenciadas de hojas de Recepción (12 columnas, sin peso ni costo).

## 7. Ejecución y Pruebas

```bash
mvn clean test
mvn javafx:run
```
