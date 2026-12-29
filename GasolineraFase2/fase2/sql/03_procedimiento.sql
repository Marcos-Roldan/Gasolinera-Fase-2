-- ============================================================================
-- FASE 2 - SCRIPT 03: PROCEDIMIENTO ALMACENADO
-- Necesidad real: antes de cobrar o cerrar un ticket, la gasolinera necesita
-- saber total de lineas, total ya pagado y cantidad pendiente en un solo paso.
-- Se llama desde Java con CallableStatement (menu opcion 15).
-- ============================================================================

DELIMITER $$

DROP PROCEDURE IF EXISTS sp_resumen_ticket$$
CREATE PROCEDURE sp_resumen_ticket(
    IN  p_id_venta INT,
    OUT p_total_lineas DECIMAL(10,2),
    OUT p_total_pagos DECIMAL(10,2),
    OUT p_pendiente DECIMAL(10,2),
    OUT p_estado VARCHAR(20)
)
BEGIN
    SELECT COALESCE(SUM(importe_linea), 0) INTO p_total_lineas
    FROM linea_venta WHERE id_venta = p_id_venta;

    SELECT COALESCE(SUM(importe), 0) INTO p_total_pagos
    FROM pago WHERE id_venta = p_id_venta;

    SET p_pendiente = p_total_lineas - p_total_pagos;

    SELECT estado INTO p_estado FROM venta WHERE id = p_id_venta;
END$$

DELIMITER ;
