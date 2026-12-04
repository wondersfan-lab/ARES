CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- ADVERTENCIA: NO descomentar ni ejecutar en producción o sobre datos existentes.
-- DROP SCHEMA IF EXISTS ares CASCADE; borraría todas las tablas y registros del esquema ares.
-- DROP SCHEMA IF EXISTS ares CASCADE;
CREATE SCHEMA IF NOT EXISTS ares;

CREATE TABLE ares.usuario (
    id_usuario      SERIAL       PRIMARY KEY,
    nombre          VARCHAR(100) NOT NULL,
    telefono        VARCHAR(20),
    email           VARCHAR(100) UNIQUE,
    usuario         VARCHAR(50)  NOT NULL UNIQUE,
    contrasena_hash VARCHAR(255) NOT NULL,
    rol             VARCHAR(20)  NOT NULL
                    CONSTRAINT ck_usuario_rol CHECK (rol IN ('ADMINISTRADOR', 'OPERADOR')),
    activo          BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE ares.transportadora (
    id_transportadora  SERIAL       PRIMARY KEY,
    nombre             VARCHAR(100) NOT NULL UNIQUE,
    nit                VARCHAR(30)  UNIQUE,
    telefono_contacto  VARCHAR(20),
    direccion          VARCHAR(150),
    tipo_servicio      VARCHAR(20)  NOT NULL DEFAULT 'AMBOS'
                       CONSTRAINT ck_transportadora_servicio CHECK (tipo_servicio IN ('ENVIO', 'RECEPCION', 'AMBOS')),
    prefijo_guia       VARCHAR(5)   NOT NULL
                       CONSTRAINT uq_transportadora_prefijo_guia UNIQUE
                       CONSTRAINT ck_transportadora_prefijo_guia CHECK (prefijo_guia ~ '^[A-Z]{2,5}$'),
    activo             BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE ares.tarifa (
    id_tarifa          SERIAL        PRIMARY KEY,
    id_transportadora  INT           NOT NULL
                       REFERENCES ares.transportadora(id_transportadora) ON DELETE RESTRICT,
    peso_min           NUMERIC(8,2)  NOT NULL CONSTRAINT ck_tarifa_peso_min CHECK (peso_min >= 0),
    peso_max           NUMERIC(8,2)  NOT NULL,
    valor              NUMERIC(10,2) NOT NULL CONSTRAINT ck_tarifa_valor CHECK (valor >= 0),
    created_at         TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_tarifa_rango CHECK (peso_max > peso_min)
);

CREATE TABLE ares.operacion (
    id_operacion           SERIAL        PRIMARY KEY,
    id_transportadora      INT           NOT NULL
                           REFERENCES ares.transportadora(id_transportadora) ON DELETE RESTRICT,
    id_usuario             INT           NOT NULL
                           REFERENCES ares.usuario(id_usuario) ON DELETE RESTRICT,
    tipo                   VARCHAR(20)   NOT NULL
                           CONSTRAINT ck_operacion_tipo CHECK (tipo IN ('ENVIO', 'RECEPCION')),
    guia                   VARCHAR(50)   NOT NULL,
    fecha                  DATE          NOT NULL DEFAULT (timezone('America/Bogota', now()))::date,
    hora                   TIME(0)       NOT NULL DEFAULT (timezone('America/Bogota', now()))::time(0),
    estado                 VARCHAR(20)   NOT NULL DEFAULT 'REGISTRADO'
                           CONSTRAINT ck_operacion_estado CHECK (estado IN ('REGISTRADO', 'ENTREGADO', 'CANCELADO')),
    remitente              VARCHAR(100)  NOT NULL,
    destinatario           VARCHAR(100)  NOT NULL,
    documento_destinatario VARCHAR(30),
    telefono_destinatario  VARCHAR(20),
    peso                   NUMERIC(8,2)  CONSTRAINT ck_operacion_peso CHECK (peso > 0),
    costo                  NUMERIC(10,2) CONSTRAINT ck_operacion_costo CHECK (costo >= 0),
    observaciones          TEXT,
    fecha_hora_entrega     TIMESTAMPTZ,
    nombre_receptor        VARCHAR(100),
    documento_receptor     VARCHAR(30),
    id_usuario_entrega     INT
                           REFERENCES ares.usuario(id_usuario) ON DELETE RESTRICT,
    created_at             TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_operacion_guia UNIQUE (id_transportadora, guia, tipo),
    CONSTRAINT ck_operacion_envio_peso_costo CHECK (
        tipo = 'RECEPCION' OR (peso IS NOT NULL AND costo IS NOT NULL)
    ),
    CONSTRAINT ck_operacion_entrega_completa CHECK (
        estado <> 'ENTREGADO' OR (
            fecha_hora_entrega IS NOT NULL
            AND nombre_receptor IS NOT NULL
            AND documento_receptor IS NOT NULL
            AND id_usuario_entrega IS NOT NULL
        )
    )
);

CREATE TABLE ares.paquete (
    id_paquete       SERIAL       PRIMARY KEY,
    id_operacion     INT          NOT NULL
                     REFERENCES ares.operacion(id_operacion) ON DELETE RESTRICT,
    nombre_producto  VARCHAR(100) NOT NULL,
    descripcion      TEXT,
    cantidad         INT          NOT NULL DEFAULT 1
                     CONSTRAINT ck_paquete_cantidad CHECK (cantidad > 0),
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE OR REPLACE FUNCTION ares.fn_validar_solapamiento_tarifa()
RETURNS TRIGGER AS $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM ares.tarifa t
        WHERE t.id_transportadora = NEW.id_transportadora
          AND t.id_tarifa <> COALESCE(NEW.id_tarifa, -1)
          AND NEW.peso_min < t.peso_max
          AND NEW.peso_max > t.peso_min
    ) THEN
        RAISE EXCEPTION 'El rango de peso [%, %) kg se solapa con una tarifa existente para la transportadora %',
            NEW.peso_min, NEW.peso_max, NEW.id_transportadora;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_tarifa_sin_solapamiento
BEFORE INSERT OR UPDATE ON ares.tarifa
FOR EACH ROW
EXECUTE FUNCTION ares.fn_validar_solapamiento_tarifa();

CREATE OR REPLACE FUNCTION ares.fn_validar_transicion_estado()
RETURNS TRIGGER AS $$
BEGIN
    IF OLD.estado <> NEW.estado AND OLD.estado <> 'REGISTRADO' THEN
        RAISE EXCEPTION 'Transición de estado no permitida: una operación en estado % no puede pasar a %',
            OLD.estado, NEW.estado;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_operacion_transicion_estado
BEFORE UPDATE OF estado ON ares.operacion
FOR EACH ROW
EXECUTE FUNCTION ares.fn_validar_transicion_estado();

CREATE INDEX idx_operacion_fecha            ON ares.operacion (fecha);
CREATE INDEX idx_operacion_guia             ON ares.operacion (guia);
CREATE INDEX idx_operacion_estado           ON ares.operacion (estado);
CREATE INDEX idx_operacion_transportadora   ON ares.operacion (id_transportadora);
CREATE INDEX idx_operacion_usuario          ON ares.operacion (id_usuario);
CREATE INDEX idx_operacion_usuario_entrega  ON ares.operacion (id_usuario_entrega);
CREATE INDEX idx_tarifa_transportadora      ON ares.tarifa (id_transportadora);
CREATE INDEX idx_paquete_operacion          ON ares.paquete (id_operacion);

INSERT INTO ares.usuario (nombre, telefono, email, usuario, contrasena_hash, rol) VALUES
    ('Administrador Inicial', '3105550100', 'admin@ares.com',     'admin',     crypt('admin123',    gen_salt('bf', 10)), 'ADMINISTRADOR'),
    ('Operador Uno',          '3001234567', 'operador1@ares.com', 'operador1', crypt('operador123', gen_salt('bf', 10)), 'OPERADOR')
ON CONFLICT (usuario) DO NOTHING;

INSERT INTO ares.transportadora (nombre, nit, telefono_contacto, direccion, tipo_servicio, prefijo_guia) VALUES
    ('Mercado Libre', '900111222-1', '6015550101', 'Centro Logístico Norte, Cali', 'RECEPCION', 'ML'),
    ('Envía',         '800222333-2', '6025550202', 'Av. 3N # 45-20, Cali',         'ENVIO',     'ENV'),
    ('Coordinadora',  '890333444-3', '6025550303', 'Calle 15 # 28-10, Cali',       'ENVIO',     'CRD')
ON CONFLICT (nombre) DO NOTHING;

INSERT INTO ares.tarifa (id_transportadora, peso_min, peso_max, valor)
SELECT t.id_transportadora, g::numeric(8,2), (g + 1)::numeric(8,2), (8000 + g * 2400)::numeric(10,2)
FROM ares.transportadora t
CROSS JOIN generate_series(0, 49) AS g
WHERE t.nombre = 'Envía'
  AND NOT EXISTS (SELECT 1 FROM ares.tarifa x WHERE x.id_transportadora = t.id_transportadora);

INSERT INTO ares.tarifa (id_transportadora, peso_min, peso_max, valor)
SELECT t.id_transportadora, g::numeric(8,2), (g + 1)::numeric(8,2), (8500 + g * 2200)::numeric(10,2)
FROM ares.transportadora t
CROSS JOIN generate_series(0, 49) AS g
WHERE t.nombre = 'Coordinadora'
  AND NOT EXISTS (SELECT 1 FROM ares.tarifa x WHERE x.id_transportadora = t.id_transportadora);

INSERT INTO ares.operacion (
    id_transportadora, id_usuario, tipo, guia, fecha, hora, estado,
    remitente, destinatario, telefono_destinatario, peso, costo, observaciones,
    fecha_hora_entrega, nombre_receptor, documento_receptor, id_usuario_entrega
)
SELECT
    t.id_transportadora,
    u.id_usuario,
    v.tipo,
    v.guia,
    ((now() AT TIME ZONE 'America/Bogota')::date - v.dias),
    v.hora::time,
    v.estado,
    v.remitente,
    v.destinatario,
    v.telefono_dest,
    v.peso,
    v.costo,
    v.obs,
    CASE WHEN v.estado = 'ENTREGADO' THEN now() - (v.dias || ' days')::interval ELSE NULL END,
    v.receptor,
    v.doc_receptor,
    ue.id_usuario
FROM (VALUES
    ('Envía',         'admin',     'ENVIO',     'ENV-2026-001', 0, '08:15', 'REGISTRADO', 'Tienda La 14',      'Carlos Pérez',     '3104458821',  0.50, 10500.00, 'Entrega prioritaria',     NULL,              NULL,         NULL),
    ('Coordinadora',  'operador1', 'ENVIO',     'CRD-2026-001', 0, '09:40', 'REGISTRADO', 'Ana Gómez',         'Luis Martínez',    '3157729904',  3.20, 17600.00, 'Contenido frágil',        NULL,              NULL,         NULL),
    ('Mercado Libre', 'admin',     'RECEPCION', 'ML-2026-001',  0, '10:20', 'REGISTRADO', 'Mercado Libre',     'Juan Torres',      '3018893312',  NULL, NULL,     'Caja mediana sellada',    NULL,              NULL,         NULL),
    ('Envía',         'operador1', 'ENVIO',     'ENV-2026-002', 0, '11:05', 'ENTREGADO',  'Boutique Sol',      'María Rojas',      '3206614430',  7.00, 24900.00, NULL,                      'María Rojas',     '1144098712', 'operador1'),
    ('Coordinadora',  'operador1', 'ENVIO',     'CRD-2026-005', 0, '12:10', 'REGISTRADO', 'Ferretería El Sol', 'Jorge Ramírez',    '3173321190', 15.50, 44000.00, 'Caja pesada',             NULL,              NULL,         NULL),
    ('Mercado Libre', 'operador1', 'RECEPCION', 'ML-2026-002',  0, '14:30', 'ENTREGADO',  'Mercado Libre',     'Sofía Díaz',       '3189901123',  NULL, NULL,     'Entregado en mostrador',  'Sofía Díaz',      '1006452310', 'operador1'),
    ('Mercado Libre', 'operador1', 'RECEPCION', 'ML-2026-006',  0, '15:20', 'REGISTRADO', 'Mercado Libre',     'Paula Mendoza',    '3045567788',  NULL, NULL,     'Sobre sellado',           NULL,              NULL,         NULL),
    ('Coordinadora',  'admin',     'ENVIO',     'CRD-2026-002', 1, '08:50', 'ENTREGADO',  'Papelería Cali',    'Pedro Ruiz',       '3113345567', 12.00, 35200.00, NULL,                      'Pedro Ruiz',      '16789234',   'admin'),
    ('Mercado Libre', 'operador1', 'RECEPCION', 'ML-2026-007',  1, '11:30', 'REGISTRADO', 'Mercado Libre',     'Esteban Morales',  '3192234455',  NULL, NULL,     'Pendiente por reclamar',  NULL,              NULL,         NULL),
    ('Envía',         'operador1', 'ENVIO',     'ENV-2026-003', 1, '15:10', 'CANCELADO',  'Carlos Pérez',      'Laura Vega',       '3142236678',  4.50, 20100.00, 'Cliente canceló envío',   NULL,              NULL,         NULL),
    ('Mercado Libre', 'admin',     'RECEPCION', 'ML-2026-003',  1, '16:45', 'ENTREGADO',  'Mercado Libre',     'Andrés López',     '3007784455',  NULL, NULL,     NULL,                      'Andrés López',    '1107523890', 'admin'),
    ('Coordinadora',  'operador1', 'ENVIO',     'CRD-2026-003', 2, '10:00', 'ENTREGADO',  'Tienda La 14',      'Camila Soto',      '3165543321',  0.50, 11000.00, NULL,                      'Camila Soto',     '1143889021', 'operador1'),
    ('Mercado Libre', 'admin',     'RECEPCION', 'ML-2026-004',  2, '13:25', 'ENTREGADO',  'Mercado Libre',     'Diego Herrera',    '3129087765',  NULL, NULL,     NULL,                      'Diego Herrera',   '94512088',   'operador1'),
    ('Envía',         'admin',     'ENVIO',     'ENV-2026-005', 2, '16:05', 'ENTREGADO',  'Repuestos Valle',   'Héctor Vargas',    '3216678899', 22.00, 60900.00, 'Repuestos metálicos',     'Héctor Vargas',   '14887231',   'operador1'),
    ('Envía',         'operador1', 'ENVIO',     'ENV-2026-004', 3, '09:15', 'ENTREGADO',  'Calzado Moderno',   'Natalia Ospina',   '3134456677',  2.40, 15300.00, NULL,                      'Natalia Ospina',  '1144201934', 'operador1'),
    ('Coordinadora',  'admin',     'ENVIO',     'CRD-2026-006', 3, '14:40', 'CANCELADO',  'Librería Central',  'Felipe Castro',    '3021122334',  1.50, 13200.00, 'Dirección incorrecta',    NULL,              NULL,         NULL),
    ('Coordinadora',  'operador1', 'ENVIO',     'CRD-2026-004', 5, '10:30', 'ENTREGADO',  'Cosméticos Bella',  'Juliana Ortiz',    '3185566778',  5.00, 19800.00, 'No apilar',               'Juliana Ortiz',   '1005987612', 'operador1'),
    ('Mercado Libre', 'operador1', 'RECEPCION', 'ML-2026-005',  5, '17:00', 'ENTREGADO',  'Mercado Libre',     'Sebastián Cruz',   '3118899001',  NULL, NULL,     'Recogido por familiar',   'Martha Cruz',     '31945120',   'operador1'),
    ('Envía',         'admin',     'ENVIO',     'ENV-2026-006', 7, '09:00', 'ENTREGADO',  'Café del Quindío',  'Ricardo Mejía',    '3109988776',  9.20, 32100.00, 'Producto alimenticio',    'Ricardo Mejía',   '16450921',   'admin'),
    ('Mercado Libre', 'operador1', 'RECEPCION', 'ML-2026-008',  7, '16:15', 'ENTREGADO',  'Mercado Libre',     'Daniela Paredes',  '3152233445',  NULL, NULL,     NULL,                      'Daniela Paredes', '1144156789', 'operador1')
) AS v(transportadora, usuario, tipo, guia, dias, hora, estado, remitente, destinatario, telefono_dest, peso, costo, obs, receptor, doc_receptor, usuario_entrega)
JOIN ares.transportadora t ON t.nombre = v.transportadora
JOIN ares.usuario u        ON u.usuario = v.usuario
LEFT JOIN ares.usuario ue  ON ue.usuario = v.usuario_entrega;

INSERT INTO ares.paquete (id_operacion, nombre_producto, descripcion, cantidad)
SELECT o.id_operacion, v.producto, v.descripcion, v.cantidad
FROM (VALUES
    ('ENV-2026-001', 'Camiseta deportiva',     'Talla M, color azul',           2),
    ('CRD-2026-001', 'Juego de vasos',         'Vidrio templado, caja de 6',    1),
    ('ENV-2026-002', 'Chaqueta impermeable',   'Talla L, negra',                1),
    ('ENV-2026-002', 'Bufanda tejida',         'Lana gris',                     2),
    ('CRD-2026-005', 'Taladro percutor',       '750W con maletín plástico',     1),
    ('CRD-2026-005', 'Juego de brocas',        'Acero rápido x 12 unidades',    2),
    ('ML-2026-001',  'Audífonos inalámbricos', 'Bluetooth 5.3, estuche carga',  1),
    ('ML-2026-002',  'Libro técnico',          'Programación en Java 21',       1),
    ('CRD-2026-002', 'Resmas de papel carta',  'Paquete de 500 hojas',          4),
    ('ENV-2026-005', 'Kit de frenos',          'Discos y pastillas delanteras', 1),
    ('ENV-2026-004', 'Tenis deportivos',       'Talla 38, color blanco',        1),
    ('CRD-2026-004', 'Kit cuidado facial',     'Caja sellada con 5 productos',  3),
    ('ENV-2026-006', 'Café especial molido',   'Bolsas de 500g origen Quindío', 6),
    ('ML-2026-008',  'Teclado mecánico',       'Switch rojo, retroiluminado',   1),
    ('CRD-2026-003', 'Documentos legales',     'Carpeta sellada confidencial',  1),
    ('ML-2026-007',  'Mouse ergonómico',       'Inalámbrico USB-C',             1)
) AS v(guia, producto, descripcion, cantidad)
JOIN ares.operacion o ON o.guia = v.guia;

SELECT setval('ares.usuario_id_usuario_seq',               COALESCE((SELECT MAX(id_usuario)        FROM ares.usuario), 1));
SELECT setval('ares.transportadora_id_transportadora_seq', COALESCE((SELECT MAX(id_transportadora) FROM ares.transportadora), 1));
SELECT setval('ares.tarifa_id_tarifa_seq',                 COALESCE((SELECT MAX(id_tarifa)         FROM ares.tarifa), 1));
SELECT setval('ares.operacion_id_operacion_seq',           COALESCE((SELECT MAX(id_operacion)      FROM ares.operacion), 1));
SELECT setval('ares.paquete_id_paquete_seq',               COALESCE((SELECT MAX(id_paquete)        FROM ares.paquete), 1));

SELECT id_usuario, nombre, usuario, rol, activo, LEFT(contrasena_hash, 15) || '...' AS hash_bcrypt
FROM ares.usuario
ORDER BY id_usuario;

SELECT o.id_operacion, o.fecha, o.hora, t.nombre AS transportadora, o.tipo, o.guia,
       o.estado, o.destinatario, o.telefono_destinatario, o.peso, o.costo,
       o.nombre_receptor, o.documento_receptor
FROM ares.operacion o
JOIN ares.transportadora t ON t.id_transportadora = o.id_transportadora
ORDER BY o.fecha DESC, o.hora DESC;
