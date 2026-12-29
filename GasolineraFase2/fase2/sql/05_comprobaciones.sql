-- ============================================================================
-- FASE 2 - SCRIPT 05: COMPROBACIONES Y ERRORES DELIBERADOS
-- Ejecutable en MySQL Workbench sobre gasolinera_test.
-- Las sentencias de error estan comentadas: descomenta una a una para probar.
-- ============================================================================

USE gasolinera_test;

-- 1. COMPROBACIONES DE ÉXITO (tickets con sus líneas, productos y pagos)
SELECT e.codigo_interno, e.nombre_comercial, c.serie_ticket, c.texto_pie
FROM estacion e JOIN configuracion_facturacion c ON e.id_configuracion = c.id;

SELECT id, referencia_comercial, descripcion, modalidad, precio_venta, estado FROM producto;

SELECT v.referencia_ticket, l.numero_orden, p.descripcion, l.cantidad,
       l.precio_unitario_aplicado, l.importe_linea
FROM venta v
JOIN linea_venta l ON v.id = l.id_venta
JOIN producto p ON l.id_producto = p.id
ORDER BY v.id, l.numero_orden;

-- Resumen de un ticket (lo mismo que hace el procedimiento almacenado)
CALL sp_resumen_ticket(1, @total_lineas, @total_pagos, @pendiente, @estado);
SELECT @total_lineas AS total_lineas, @total_pagos AS total_pagos,
       @pendiente AS pendiente, @estado AS estado;

-- 2. PRUEBA DEL TRIGGER trg_historial_precio
SELECT id, precio_venta FROM producto WHERE id = 1;
SELECT * FROM historial_precio WHERE id_producto = 1 ORDER BY fecha_cambio, id;

-- (a) Cambio de precio: debe añadirse 1 fila en historial_precio
UPDATE producto SET precio_venta = 1.719 WHERE id = 1;

-- (b) Guardar el mismo precio: NO debe añadir fila
UPDATE producto SET precio_venta = 1.719 WHERE id = 1;

-- (c) Cambiar solo la descripción: NO debe añadir fila
UPDATE producto SET descripcion = 'Gasolina sin plomo 95 octanos optimizada' WHERE id = 1;

-- (d) Cambio de precio seguido de ROLLBACK: se revierten precio E historial
START TRANSACTION;
UPDATE producto SET precio_venta = 1.800 WHERE id = 1;
SELECT * FROM historial_precio WHERE id_producto = 1 ORDER BY id DESC LIMIT 1;
ROLLBACK;
SELECT precio_venta FROM producto WHERE id = 1;                    -- sigue en 1.719
SELECT COUNT(*) AS registros FROM historial_precio WHERE id_producto = 1;

-- (e) Ticket anterior conserva el precio cobrado (1.659), no el actual
SELECT v.referencia_ticket, l.precio_unitario_aplicado, l.importe_linea
FROM venta v JOIN linea_venta l ON v.id = l.id_venta
WHERE v.id = 1 AND l.id_producto = 1;

-- 3. ERRORES DELIBERADOS (descomenta uno a uno; todos deben fallar)

-- UNIQUE: documento_identidad repetido
-- INSERT INTO empleado (numero_interno, documento_identidad, nombre, telefono, email, fecha_incorporacion, id_estacion)
-- VALUES ('EMP-999', '12345678A', 'Prueba Duplicado', '600000000', 'error@email.com', '2026-01-01', 1);

-- CHECK: precio negativo (chk_precio_positivo)
-- INSERT INTO producto (referencia_comercial, descripcion, precio_venta, modalidad, formato_envase)
-- VALUES ('PROD-ERR', 'Producto erróneo', -2.500, 'ENVASADO', 'Unidad');

-- FOREIGN KEY: estacion inexistente
-- INSERT INTO surtidor (codigo_equipo, numero_visible, tipo_combustible, estado_servicio, id_estacion)
-- VALUES ('SURT-99', 99, 'Gasolina', 'OPERATIVO', 9999);

-- TRIGGER trg_pago_no_excede_venta: pagos que superan el total del ticket 1 (96.35)
-- INSERT INTO pago (id_venta, importe, medio_pago) VALUES (1, 1.00, 'EFECTIVO');

-- TRIGGER trg_devolucion_no_excede_linea: la línea 2 ya se devolvió completa (1.000 de 1.000)
-- INSERT INTO devolucion (id_linea_venta, id_empleado, cantidad_devuelta, importe_reintegrado, motivo)
-- VALUES (2, 2, 0.500, 15.00, 'Prueba devolución excesiva');

-- 4. DEVOLUCIONES SIMULTÁNEAS (se comprueba desde Java: opción 16 y JUnit)
-- Dos conexiones intentan devolver 6.000 y 6.000 de una línea con 10.000 pendientes.
-- Cada una por separado sería válida, pero juntas superan el límite.
-- Java bloquea la fila con SELECT ... FOR UPDATE y MySQL vuelve a comprobarlo
-- en trg_devolucion_no_excede_linea, así que solo se registra la primera.
