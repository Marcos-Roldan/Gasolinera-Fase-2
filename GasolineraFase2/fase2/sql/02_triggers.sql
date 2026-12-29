-- ============================================================================
-- FASE 2 - SCRIPT 02: TRIGGERS MySQL
-- 1) trg_historial_precio: trigger de la Fase 1 (obligatorio).
-- 2) trg_pago_no_excede_venta y trg_devolucion_no_excede_linea:
--    controles pendientes de la Fase 1 que ahora refuerza MySQL.
--    Java tambien los comprueba antes de insertar para dar mensajes claros,
--    pero MySQL es la ultima barrera (por ejemplo, ante concurrencia).
-- ============================================================================

DELIMITER $$

DROP TRIGGER IF EXISTS trg_historial_precio$$
CREATE TRIGGER trg_historial_precio
    BEFORE UPDATE ON producto
    FOR EACH ROW
BEGIN
    IF OLD.precio_venta <> NEW.precio_venta THEN
        INSERT INTO historial_precio (id_producto, precio_anterior, precio_nuevo, fecha_cambio)
        VALUES (OLD.id, OLD.precio_venta, NEW.precio_venta, NOW());
    END IF;
END$$

DROP TRIGGER IF EXISTS trg_pago_no_excede_venta$$
CREATE TRIGGER trg_pago_no_excede_venta
    BEFORE INSERT ON pago
    FOR EACH ROW
BEGIN
    DECLARE v_total DECIMAL(10,2);
    DECLARE v_pagado DECIMAL(10,2);
    DECLARE v_estado VARCHAR(20);

    SELECT COALESCE(SUM(importe_linea), 0) INTO v_total
    FROM linea_venta WHERE id_venta = NEW.id_venta;

    SELECT COALESCE(SUM(importe), 0) INTO v_pagado
    FROM pago WHERE id_venta = NEW.id_venta;

    SELECT estado INTO v_estado FROM venta WHERE id = NEW.id_venta;

    IF v_estado = 'ANULADA' THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'No se puede cobrar una venta ANULADA';
    END IF;

    IF (v_pagado + NEW.importe) > v_total THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'La suma de pagos supera el total de la venta';
    END IF;
END$$

DROP TRIGGER IF EXISTS trg_devolucion_no_excede_linea$$
CREATE TRIGGER trg_devolucion_no_excede_linea
    BEFORE INSERT ON devolucion
    FOR EACH ROW
BEGIN
    DECLARE v_cantidad DECIMAL(10,3);
    DECLARE v_devuelta DECIMAL(10,3);

    SELECT cantidad INTO v_cantidad
    FROM linea_venta WHERE id = NEW.id_linea_venta;

    SELECT COALESCE(SUM(cantidad_devuelta), 0) INTO v_devuelta
    FROM devolucion WHERE id_linea_venta = NEW.id_linea_venta;

    IF (v_devuelta + NEW.cantidad_devuelta) > v_cantidad THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'La devolucion acumulada supera las unidades de la linea';
    END IF;
END$$

DELIMITER ;
