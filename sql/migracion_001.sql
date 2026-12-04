-- =============================================================================
-- ARES - Migración 001 (idempotente y transaccional)
-- Ejecutar en el editor SQL de Neon sobre el esquema ares existente.
-- NO borra datos existentes. Se puede ejecutar dos veces seguidas sin error.
-- =============================================================================

BEGIN;

-- -----------------------------------------------------------------------------
-- 1. Prefijo de guía en ares.transportadora (Tarea C)
-- -----------------------------------------------------------------------------
ALTER TABLE ares.transportadora
    ADD COLUMN IF NOT EXISTS prefijo_guia VARCHAR(5);

UPDATE ares.transportadora
SET prefijo_guia = 'ML'
WHERE prefijo_guia IS NULL
  AND LOWER(TRIM(nombre)) = 'mercado libre';

UPDATE ares.transportadora
SET prefijo_guia = 'ENV'
WHERE prefijo_guia IS NULL
  AND LOWER(TRANSLATE(TRIM(nombre), 'ÁÉÍÓÚÜÑáéíóúüñ', 'AEIOUUNaeiouun')) = 'envia';

UPDATE ares.transportadora
SET prefijo_guia = 'CRD'
WHERE prefijo_guia IS NULL
  AND LOWER(TRIM(nombre)) = 'coordinadora';

-- Para cualquier otra transportadora sin prefijo: 3 primeras letras sin tildes en mayúscula,
-- garantizando unicidad con sufijos alfabéticos A-Z (cumple ^[A-Z]{2,5}$).
DO $$
DECLARE
    rec RECORD;
    base_pref VARCHAR(5);
    candidato VARCHAR(5);
    sufijo_idx INT;
    letras CONSTANT TEXT := 'ABCDEFGHIJKLMNOPQRSTUVWXYZ';
BEGIN
    FOR rec IN
        SELECT id_transportadora, nombre
        FROM ares.transportadora
        WHERE prefijo_guia IS NULL
        ORDER BY id_transportadora
    LOOP
        base_pref := UPPER(REGEXP_REPLACE(
            TRANSLATE(rec.nombre, 'ÁÉÍÓÚÜÑáéíóúüñ', 'AEIOUUNAEIOUUN'),
            '[^A-Za-z]', '', 'g'
        ));
        IF LENGTH(base_pref) < 2 THEN
            base_pref := RPAD(base_pref, 2, 'X');
        END IF;
        base_pref := LEFT(base_pref, 3);
        candidato := base_pref;
        sufijo_idx := 1;

        WHILE EXISTS (
            SELECT 1
            FROM ares.transportadora
            WHERE prefijo_guia = candidato
              AND id_transportadora <> rec.id_transportadora
        ) LOOP
            IF sufijo_idx <= 26 THEN
                candidato := LEFT(base_pref, 3) || SUBSTR(letras, sufijo_idx, 1);
            ELSE
                candidato := LEFT(base_pref, 2)
                          || SUBSTR(letras, (((sufijo_idx - 1) / 26) % 26) + 1, 1)
                          || SUBSTR(letras, ((sufijo_idx - 1) % 26) + 1, 1);
            END IF;
            sufijo_idx := sufijo_idx + 1;
        END LOOP;

        UPDATE ares.transportadora
        SET prefijo_guia = candidato
        WHERE id_transportadora = rec.id_transportadora;
    END LOOP;
END $$;

ALTER TABLE ares.transportadora
    ALTER COLUMN prefijo_guia SET NOT NULL;

ALTER TABLE ares.transportadora
    DROP CONSTRAINT IF EXISTS ck_transportadora_prefijo_guia;
ALTER TABLE ares.transportadora
    ADD CONSTRAINT ck_transportadora_prefijo_guia
    CHECK (prefijo_guia ~ '^[A-Z]{2,5}$');

ALTER TABLE ares.transportadora
    DROP CONSTRAINT IF EXISTS uq_transportadora_prefijo_guia;
ALTER TABLE ares.transportadora
    ADD CONSTRAINT uq_transportadora_prefijo_guia
    UNIQUE (prefijo_guia);

-- -----------------------------------------------------------------------------
-- 2. Cédula del destinatario en ares.operacion (Tarea F)
-- Sin NOT NULL ni CHECK en la base para tolerar recepciones antiguas; se valida en la app.
-- -----------------------------------------------------------------------------
ALTER TABLE ares.operacion
    ADD COLUMN IF NOT EXISTS documento_destinatario VARCHAR(30);

-- Rellenar recepciones antiguas con documento_receptor cuando exista
UPDATE ares.operacion
SET documento_destinatario = documento_receptor
WHERE tipo = 'RECEPCION'
  AND documento_destinatario IS NULL
  AND documento_receptor IS NOT NULL
  AND TRIM(documento_receptor) <> '';

-- -----------------------------------------------------------------------------
-- 3. Diagnóstico y futuro índice único (1 guía = 1 paquete) — COMENTADO
-- Ejecutar primero la consulta de diagnóstico; cuando devuelva 0 filas
-- (después de limpiar guías antiguas con varios paquetes), activar el índice:
--
-- SELECT o.id_operacion, o.guia, o.tipo, COUNT(p.id_paquete) AS cantidad_paquetes
-- FROM ares.operacion o
-- JOIN ares.paquete p ON p.id_operacion = o.id_operacion
-- GROUP BY o.id_operacion, o.guia, o.tipo
-- HAVING COUNT(p.id_paquete) > 1
-- ORDER BY cantidad_paquetes DESC, o.id_operacion;
--
-- CREATE UNIQUE INDEX IF NOT EXISTS uq_paquete_operacion
--     ON ares.paquete (id_operacion);
-- -----------------------------------------------------------------------------

COMMIT;
