BEGIN;

DO $$
DECLARE
    v_ok BOOLEAN;
BEGIN
    SELECT (contrasena_hash = crypt('admin123', contrasena_hash))
    INTO v_ok
    FROM ares.usuario
    WHERE usuario = 'admin' AND activo = TRUE;

    IF NOT COALESCE(v_ok, FALSE) THEN
        RAISE EXCEPTION 'FALLO PRUEBA 1: El hash BCrypt de admin no coincide con admin123';
    END IF;
    RAISE NOTICE 'OK PRUEBA 1: Hash BCrypt de admin validado correctamente.';
END $$;

DO $$
DECLARE
    v_id_envia  INT;
    v_bloqueado BOOLEAN := FALSE;
    v_detalle   TEXT;
BEGIN
    SELECT id_transportadora INTO v_id_envia FROM ares.transportadora WHERE nombre = 'Envía';
    BEGIN
        INSERT INTO ares.tarifa (id_transportadora, peso_min, peso_max, valor)
        VALUES (v_id_envia, 3.00, 8.00, 15000.00);
    EXCEPTION
        WHEN raise_exception THEN
            v_bloqueado := TRUE;
            v_detalle := SQLERRM;
    END;

    IF NOT v_bloqueado THEN
        RAISE EXCEPTION 'FALLO PRUEBA 2: Se permitió insertar una tarifa solapada (3-8 kg)';
    END IF;
    RAISE NOTICE 'OK PRUEBA 2: Tarifa solapada bloqueada correctamente (%).', v_detalle;
END $$;

DO $$
DECLARE
    v_id_envia  INT;
    v_id_admin  INT;
    v_bloqueado BOOLEAN := FALSE;
BEGIN
    SELECT id_transportadora INTO v_id_envia FROM ares.transportadora WHERE nombre = 'Envía';
    SELECT id_usuario INTO v_id_admin FROM ares.usuario WHERE usuario = 'admin';
    BEGIN
        INSERT INTO ares.operacion (id_transportadora, id_usuario, tipo, guia, remitente, destinatario)
        VALUES (v_id_envia, v_id_admin, 'ENVIO', 'ENV-99999999', 'Remitente', 'Destinatario');
    EXCEPTION
        WHEN check_violation THEN
            v_bloqueado := TRUE;
    END;

    IF NOT v_bloqueado THEN
        RAISE EXCEPTION 'FALLO PRUEBA 3: Se permitió crear un ENVIO sin peso ni costo';
    END IF;
    RAISE NOTICE 'OK PRUEBA 3: ENVIO sin peso/costo rechazado por CHECK.';
END $$;

DO $$
DECLARE
    v_id_op     INT;
    v_bloqueado BOOLEAN := FALSE;
BEGIN
    SELECT id_operacion INTO v_id_op FROM ares.operacion WHERE guia = 'ML-4589120001';
    BEGIN
        UPDATE ares.operacion
        SET estado = 'ENTREGADO'
        WHERE id_operacion = v_id_op;
    EXCEPTION
        WHEN check_violation THEN
            v_bloqueado := TRUE;
    END;

    IF NOT v_bloqueado THEN
        RAISE EXCEPTION 'FALLO PRUEBA 4: Se permitió marcar ENTREGADO sin receptor ni documento';
    END IF;
    RAISE NOTICE 'OK PRUEBA 4: ENTREGADO sin datos de entrega rechazado por CHECK.';
END $$;

DO $$
DECLARE
    v_id_op     INT;
    v_id_admin  INT;
    v_bloqueado BOOLEAN := FALSE;
    v_detalle   TEXT;
BEGIN
    SELECT id_operacion INTO v_id_op FROM ares.operacion WHERE guia = 'ENV-10452003';
    SELECT id_usuario INTO v_id_admin FROM ares.usuario WHERE usuario = 'admin';
    BEGIN
        UPDATE ares.operacion
        SET estado = 'ENTREGADO',
            fecha_hora_entrega = now(),
            nombre_receptor = 'Prueba',
            documento_receptor = '123456',
            id_usuario_entrega = v_id_admin
        WHERE id_operacion = v_id_op;
    EXCEPTION
        WHEN raise_exception THEN
            v_bloqueado := TRUE;
            v_detalle := SQLERRM;
    END;

    IF NOT v_bloqueado THEN
        RAISE EXCEPTION 'FALLO PRUEBA 5: Se permitió pasar una operación de CANCELADO a ENTREGADO';
    END IF;
    RAISE NOTICE 'OK PRUEBA 5: Transición CANCELADO -> ENTREGADO bloqueada (%).', v_detalle;
END $$;

DO $$
DECLARE
    v_id_op    INT;
    v_id_oper  INT;
    v_activas  INT;
    v_ingresos NUMERIC(12,2);
BEGIN
    SELECT id_operacion INTO v_id_op FROM ares.operacion WHERE guia = 'ML-4589120001';
    SELECT id_usuario INTO v_id_oper FROM ares.usuario WHERE usuario = 'operador1';

    UPDATE ares.operacion
    SET estado = 'ENTREGADO',
        fecha_hora_entrega = now(),
        nombre_receptor = 'Juan Torres Quintero',
        documento_receptor = '1144123456',
        id_usuario_entrega = v_id_oper
    WHERE id_operacion = v_id_op AND estado = 'REGISTRADO';

    SELECT COUNT(*) INTO v_activas FROM ares.operacion WHERE estado = 'REGISTRADO';
    SELECT COALESCE(SUM(costo), 0) INTO v_ingresos FROM ares.operacion WHERE estado <> 'CANCELADO';

    RAISE NOTICE 'OK PRUEBA 6: Entrega registrada con trazabilidad. Activas=%, Ingresos=%', v_activas, v_ingresos;
END $$;

DO $$
DECLARE
    v_id_envia   INT;
    v_valor_11kg NUMERIC(10,2);
    v_valor_50kg NUMERIC(10,2);
BEGIN
    SELECT id_transportadora INTO v_id_envia FROM ares.transportadora WHERE nombre = 'Envía';

    SELECT valor INTO v_valor_11kg
    FROM ares.tarifa
    WHERE id_transportadora = v_id_envia
      AND 11.00 > peso_min AND 11.00 <= peso_max
    LIMIT 1;

    SELECT valor INTO v_valor_50kg
    FROM ares.tarifa
    WHERE id_transportadora = v_id_envia
      AND 50.00 > peso_min AND 50.00 <= peso_max
    LIMIT 1;

    IF v_valor_11kg IS DISTINCT FROM 32000.00 THEN
        RAISE EXCEPTION 'FALLO PRUEBA 7: Tarifa esperada para 11.00 kg era 32000.00 y dio %', v_valor_11kg;
    END IF;
    IF v_valor_50kg IS DISTINCT FROM 125600.00 THEN
        RAISE EXCEPTION 'FALLO PRUEBA 7: Tarifa esperada para 50.00 kg era 125600.00 y dio %', v_valor_50kg;
    END IF;
    RAISE NOTICE 'OK PRUEBA 7: Tarifas consecutivas 1-50 kg validadas (11kg=$%, 50kg=$%).', v_valor_11kg, v_valor_50kg;
END $$;

DO $$
DECLARE
    v_bloqueado_chk BOOLEAN := FALSE;
    v_bloqueado_uq  BOOLEAN := FALSE;
BEGIN
    BEGIN
        INSERT INTO ares.transportadora (nombre, tipo_servicio, prefijo_guia)
        VALUES ('Prueba Prefijo Malo', 'ENVIO', 'e1');
    EXCEPTION
        WHEN check_violation THEN
            v_bloqueado_chk := TRUE;
    END;

    IF NOT v_bloqueado_chk THEN
        RAISE EXCEPTION 'FALLO PRUEBA 8A: Se permitió un prefijo_guia inválido (e1)';
    END IF;

    BEGIN
        INSERT INTO ares.transportadora (nombre, tipo_servicio, prefijo_guia)
        VALUES ('Prueba Prefijo Duplicado', 'ENVIO', 'ENV');
    EXCEPTION
        WHEN unique_violation THEN
            v_bloqueado_uq := TRUE;
    END;

    IF NOT v_bloqueado_uq THEN
        RAISE EXCEPTION 'FALLO PRUEBA 8B: Se permitió un prefijo_guia duplicado (ENV)';
    END IF;

    RAISE NOTICE 'OK PRUEBA 8: Restricciones CHECK y UNIQUE de prefijo_guia validadas.';
END $$;

DO $$
DECLARE
    v_id_ml         INT;
    v_id_admin      INT;
    v_bloqueado_tel BOOLEAN := FALSE;
    v_bloqueado_doc BOOLEAN := FALSE;
BEGIN
    SELECT id_transportadora INTO v_id_ml FROM ares.transportadora WHERE nombre = 'Mercado Libre';
    SELECT id_usuario INTO v_id_admin FROM ares.usuario WHERE usuario = 'admin';

    BEGIN
        INSERT INTO ares.operacion (
            id_transportadora, id_usuario, tipo, guia, remitente, destinatario,
            documento_destinatario, telefono_destinatario
        ) VALUES (
            v_id_ml, v_id_admin, 'RECEPCION', 'ML-9999111101', 'Tienda Prueba', 'Cliente Prueba Uno',
            '1144098712', '31261670901'
        );
    EXCEPTION
        WHEN check_violation THEN
            v_bloqueado_tel := TRUE;
    END;

    IF NOT v_bloqueado_tel THEN
        RAISE EXCEPTION 'FALLO PRUEBA 9A: Se permitió un teléfono de 11 dígitos';
    END IF;

    BEGIN
        INSERT INTO ares.operacion (
            id_transportadora, id_usuario, tipo, guia, remitente, destinatario,
            documento_destinatario, telefono_destinatario
        ) VALUES (
            v_id_ml, v_id_admin, 'RECEPCION', 'ML-9999222202', 'Tienda Prueba', 'Cliente Prueba Dos',
            '0123456', '3126167090'
        );
    EXCEPTION
        WHEN check_violation THEN
            v_bloqueado_doc := TRUE;
    END;

    IF NOT v_bloqueado_doc THEN
        RAISE EXCEPTION 'FALLO PRUEBA 9B: Se permitió una cédula iniciada en 0';
    END IF;

    RAISE NOTICE 'OK PRUEBA 9: Restricciones CHECK de teléfono colombiano (10 dígitos) y cédula validadas.';
END $$;

ROLLBACK;

SELECT 'usuario' AS tabla, COUNT(*) AS registros FROM ares.usuario
UNION ALL SELECT 'transportadora', COUNT(*) FROM ares.transportadora
UNION ALL SELECT 'tarifa', COUNT(*) FROM ares.tarifa
UNION ALL SELECT 'operacion', COUNT(*) FROM ares.operacion
UNION ALL SELECT 'paquete', COUNT(*) FROM ares.paquete;

SELECT t.nombre AS transportadora,
       COUNT(o.id_operacion) AS total_operaciones,
       COUNT(o.id_operacion) FILTER (WHERE o.estado = 'REGISTRADO') AS activas,
       COALESCE(SUM(o.costo) FILTER (WHERE o.estado <> 'CANCELADO'), 0) AS ingresos_totales
FROM ares.transportadora t
LEFT JOIN ares.operacion o ON o.id_transportadora = t.id_transportadora
GROUP BY t.id_transportadora, t.nombre
ORDER BY t.id_transportadora;
