# MEMORIA — Gasolinera con MySQL (Fase 2, 2º DAM · RA2)

Proyecto: `C:\2DAM\AccesoDatos\Acceso_Datos_Gasolinera\GasolineraFase2`
Formato Markdown para poder revisar los cambios línea a línea en Git (apartado 6 del enunciado).

## 1. Alcance y análisis

Se parte del proyecto Java y del esquema de la Fase 1 (18 tablas, conservados en `sql/`, `src/`, `datos/`). La Fase 2 añade una aplicación de terminal sobre **MySQL 8** en `fase2/` que permite reproducir los escenarios de negocio sin escribir SQL a mano.

El análisis se ha hecho siguiendo el enfoque de *grill-with-docs* (preguntar y documentar decisiones antes de programar): las dudas y correcciones están registradas en `CONTEXT2.md` apartados 1 y 3. El inventario objetivo del enunciado ronda las 70 historias; a continuación se presenta el catálogo de **70 historias (HU-01 a HU-70)**, agrupadas por el apartado de la Fase 1 que cubren (los nombres de apartado se deducen del esquema y de los scripts entregados en la Fase 1). **60 están implementadas** y **10 se señalan expresamente como pendientes**, para no dar por hecho nada.

Todas las operaciones pasan por las mismas capas: `Main` (menú) → `Servicios` (transacciones) → `ReglasNegocio` (reglas) → `GasolineraDAO` (SQL) → MySQL.

---

## 2. Catálogo de historias de usuario

### A. Estaciones y configuración de facturación

| ID | Apartado | Historia (qué quiere conseguir el usuario) | Criterios de aceptación / situaciones rechazadas | Menú | Clases y métodos / estado |
|----|----------|--------------------------------------------|-------------------------------------------------|------|---------------------------|
| HU-01 | Estaciones | Crear una estación junto con su configuración de facturación | Se crean configuración y estación en la misma transacción; `codigo_interno` y `id_configuracion` únicos; `siguiente_numero >= 1`. Rechaza códigos vacíos o duplicados | 6 | `Servicios.altaEstacionConConfiguracion`, `GasolineraDAO.insertarConfiguracion`, `insertarEstacion`; test `altaConjuntaCreaEstacionYConfiguracion` |
| HU-02 | Estaciones | Listar estaciones con su serie de ticket | Muestra `codigo_interno`, `nombre_comercial` y `serie_ticket` de cada estación | 17 | `GasolineraDAO.SQL_LISTAR_ESTACIONES`, `listarTexto` |
| HU-03 | Estaciones | Saber qué configuración de facturación usa cada estación | Relación 1:1 obligatoria; `ON DELETE RESTRICT` impide borrar la configuración si hay estación | 17 | `SQL_LISTAR_ESTACIONES`, FK `fk_estacion_config` (MySQL) |
| HU-04 | Estaciones | Crear una estación abierta 24 h | `abierta_24h` solo admite 0 o 1 (`CHECK chk_abierta_24h`) | 6 | `GasolineraDAO.insertarEstacion`; MySQL `chk_abierta_24h` |
| HU-05 | Estaciones | Modificar los datos o la configuración de una estación existente | Debe permitir cambiar dirección/horarios sin romper tickets previos | — | **PENDIENTE** (no implementado en la Fase 2) |

### B. Surtidores

| ID | Apartado | Historia | Criterios de aceptación / rechazos | Menú | Clases y métodos / estado |
|----|----------|----------|-----------------------------------|------|---------------------------|
| HU-06 | Surtidores | Dar de alta un surtidor en una estación | `numero_visible` único por estación, `estado_servicio` en (`OPERATIVO`, `AVERIADO`, `MANTENIMIENTO`), FK a estación existente | 21 | `Servicios.altaSurtidor`, `GasolineraDAO.insertarSurtidor`; MySQL `uq_surtidor_estacion_num`, `chk_estado_surtidor` |
| HU-07 | Surtidores | Listar todos los surtidores | Muestra id, equipo, número, combustible, estado y estación | 17 | `SQL_LISTAR_SURTIDORES` |
| HU-08 | Surtidores | Dar de baja un surtidor | **Se rechaza si es el último surtidor de su estación** (toda estación necesita al menos uno) | 7 | `Servicios.bajaSurtidor`, `ReglasNegocio.validarBajaUltimoSurtidor`; test `bajaDelUltimoSurtidorSeRechaza` |
| HU-09 | Surtidores | Intentar crear dos surtidores con el mismo número visible en una estación | MySQL rechaza por `UNIQUE (id_estacion, numero_visible)` | 21 | MySQL `uq_surtidor_estacion_num` |
| HU-10 | Surtidores | Cambiar el estado de un surtidor a AVERIADO o MANTENIMIENTO | Solo estados permitidos por el `CHECK` | — | **PENDIENTE** (la alta sí valida el estado; falta un `UPDATE` dedicado) |

### C. Empleados y supervisión

| ID | Apartado | Historia | Criterios de aceptación / rechazos | Menú | Clases y métodos / estado |
|----|----------|----------|-----------------------------------|------|---------------------------|
| HU-11 | Personal | Listar empleados con su estación y supervisor | Muestra id, número interno, nombre, estación y supervisor | 17 | `SQL_LISTAR_EMPLEADOS` |
| HU-12 | Personal | Consultar los datos de los empleados de una estación | Se filtra por `id_estacion` en el listado | 17 | `SQL_LISTAR_EMPLEADOS` (y FK de MySQL `fk_empleado_estacion`) |
| HU-13 | Supervisión | Asignar un supervisor a un empleado | El supervisor debe existir; `ON DELETE SET NULL` si se borra al supervisor | 8 | `Servicios.asignarSupervisor`, `GasolineraDAO.actualizarSupervisor` |
| HU-14 | Supervisión | Intentar que un empleado se supervise a sí mismo | **Rechazado** con mensaje claro | 8 | `ReglasNegocio.validarCicloSupervision`; test `cicloDeSupervisionSeRechaza` |
| HU-15 | Supervisión | Intentar crear un ciclo de supervisión (1→2→1) | **Rechazado** recorriendo la cadena de supervisores con un conjunto de visitados | 8 | `ReglasNegocio.validarCicloSupervision` |
| HU-16 | Personal | Dar de baja un empleado sin borrar sus ventas ni incidencias | FKs con `RESTRICT`/`SET NULL` | — | **PENDIENTE** |

### D. Funciones, acreditaciones y límites

| ID | Apartado | Historia | Criterios de aceptación / rechazos | Menú | Clases y métodos / estado |
|----|----------|----------|-----------------------------------|------|---------------------------|
| HU-17 | Funciones | Asignar una función (`CAJERO`, `EXPENDEDOR`, `RESPONSABLE_TIENDA`, `JEFE_ESTACION`) con fechas y límite de devolución | `fecha_fin >= fecha_inicio` o nula; `CHECK chk_tipo_funcion`; `limite_devolucion` se usa después en devoluciones | 9 | `Servicios.asignarFuncion`, `GasolineraDAO.insertarAsignacionFuncion` |
| HU-18 | Funciones | Listar las funciones asignadas | Muestra empleado, tipo, inicio y fin | 17 | `SQL_LISTAR_FUNCIONES` |
| HU-19 | Funciones | Rechazar dos funciones del mismo empleado con periodos solapados | La comprobación SQL contempla `fecha_fin IS NULL` (función abierta) | 9 | `ReglasNegocio.validarSolapamientoFuncion`; test `solapamientoDePeriodosSeRechaza` |
| HU-20 | Funciones | Asignar una función en un periodo posterior sin solapamiento | Se acepta y queda disponible para validar límites | 9 | `Servicios.asignarFuncion` |
| HU-21 | Funciones | Cerrar una función poniendo `fecha_fin` | Debe ser >= `fecha_inicio` y no solapar otra función | — | **PENDIENTE** |

### E. Clientes y tarjetas de fidelización

| ID | Apartado | Historia | Criterios de aceptación / rechazos | Menú | Clases y métodos / estado |
|----|----------|----------|-----------------------------------|------|---------------------------|
| HU-22 | Clientes | Crear un cliente y asignarle tarjeta de fidelización en el mismo paso | Transacción: si falla la tarjeta, no queda el cliente; `codigo_cliente` y `numero_tarjeta` únicos | 19 | `Servicios.altaClienteConTarjeta`, `GasolineraDAO.insertarCliente`, `insertarTarjeta`; test `altaConjuntaClienteYTarjeta` |
| HU-23 | Clientes | Listar clientes | Muestra id, código, nombre y teléfono | 17 | `SQL_LISTAR_CLIENTES` |
| HU-24 | Clientes | Crear un cliente con NIF/código duplicado | MySQL rechaza por `UNIQUE (codigo_cliente)` | 19 | MySQL `cliente.codigo_cliente UNIQUE` |
| HU-25 | Tarjetas | Asignar una tarjeta a un cliente | `id_cliente` único en `tarjeta_fidelizacion` (una tarjeta por cliente) | 19 | MySQL `tarjeta_fidelizacion.id_cliente UNIQUE` |
| HU-26 | Tarjetas | Emitir una tarjeta sin asignar todavía | `fecha_asignacion` nula y `fecha_asignacion >= fecha_emision` si se rellena | 19 | `GasolineraDAO.insertarTarjeta`, `chk_fecha_tarjeta` |
| HU-27 | Clientes | Modificar o dar de baja un cliente conservando sus tickets | FKs `ON DELETE RESTRICT` en ventas e inscripciones | — | **PENDIENTE** |

### F. Productos e historial de precios

| ID | Apartado | Historia | Criterios de aceptación / rechazos | Menú | Clases y métodos / estado |
|----|----------|----------|-----------------------------------|------|---------------------------|
| HU-28 | Productos | Listar el catálogo de productos | Muestra referencia, descripción, precio (3 decimales), estado y modalidad | 1, 17 | `Servicios.listarProductos`, `GasolineraDAO.listarProductos` |
| HU-29 | Productos | Crear un producto ENVASADO con su acuerdo de suministro | `formato_envase` obligatorio, `precision_pesada` nula, precio > 0; transacción conjunta | 2 | `Servicios.altaProductoConAcuerdo`, `insertarProducto`, `insertarAcuerdo` |
| HU-30 | Productos | Crear un producto GRANEL con precisión de pesada | `precision_pesada > 0`, `formato_envase` nulo; se rechaza lo contrario | 2 | `Servicios.altaProductoConAcuerdo`; MySQL `chk_modalidad_datos` |
| HU-31 | Productos | Crear producto con precio <= 0 | Rechazado por Java y por `CHECK chk_precio_positivo` | 2 | `ReglasNegocio.validarPositivo`, MySQL `chk_precio_positivo` |
| HU-32 | Precios | Cambiar el precio de venta de un producto desde el menú | El trigger `trg_historial_precio` crea automáticamente una fila con producto, precio anterior, precio nuevo y fecha/hora | 3 | `Servicios.cambiarPrecio`, `02_triggers.sql`; test `triggerHistorialPrecioYNoDuplicados` |
| HU-33 | Precios | Consultar el historial de precios de un producto | Muestra todas las entradas ordenadas por fecha | 4 | `GasolineraDAO.listarHistorial` |
| HU-34 | Precios | Guardar el mismo precio o cambiar solo la descripción | El historial **no** cambia (`OLD.precio_venta <> NEW.precio_venta`) | 3, `05_comprobaciones.sql` | `trg_historial_precio`; test `triggerHistorialPrecioYNoDuplicados` |
| HU-35 | Productos | Retirar un producto del catálogo (`RETIRADO`) sin borrar líneas antiguas | Debe impedir añadirlo a nuevas ventas | — | **PENDIENTE** (`validarProductoActivo` ya existe para cuando se implemente) |

### G. Proveedores y acuerdos de suministro

| ID | Apartado | Historia | Criterios de aceptación / rechazos | Menú | Clases y métodos / estado |
|----|----------|----------|-----------------------------------|------|---------------------------|
| HU-36 | Proveedores | Dar de alta un proveedor | `codigo_interno` y `nif` únicos; campos obligatorios | 20 | `Servicios.altaProveedor`, `GasolineraDAO.insertarProveedor` |
| HU-37 | Proveedores | Listar proveedores | Muestra id, código, NIF y razón social | 17 | `SQL_LISTAR_PROVEEDORES` |
| HU-38 | Acuerdos | Crear producto + acuerdo de suministro en una transacción | Precio de compra > 0 y plazo >= 0; si falla el acuerdo se revierte el producto | 2 | `Servicios.altaProductoConAcuerdo`; test `transaccionConFalloSinDejarDatosAMedias` |
| HU-39 | Acuerdos | Listar acuerdos de suministro | Muestra id, proveedor, producto, precio de compra y plazo | 17 | `SQL_LISTAR_ACUERDOS` |
| HU-40 | Acuerdos | Dar de baja un acuerdo | **Se rechaza si es el último acuerdo de ese proveedor O de ese producto** | 10 | `Servicios.bajaAcuerdo`, `ReglasNegocio.validarBajaUltimoAcuerdo`; test `bajaDelUltimoAcuerdoSeRechaza` |
| HU-41 | Acuerdos | Repetir la misma pareja proveedor-producto | MySQL rechaza por `UNIQUE (id_proveedor, id_producto)` | 2 | MySQL `uq_proveedor_producto` |
| HU-42 | Proveedores | Modificar o dar de baja un proveedor con acuerdos | `ON DELETE RESTRICT` protege los acuerdos | — | **PENDIENTE** |

### H. Campañas e inscripciones

| ID | Apartado | Historia | Criterios de aceptación / rechazos | Menú | Clases y métodos / estado |
|----|----------|----------|-----------------------------------|------|---------------------------|
| HU-43 | Campañas | Crear una campaña promocional | `fecha_fin >= fecha_inicio` y **sin solapamiento** con campañas existentes | 11 | `Servicios.crearCampana`, `ReglasNegocio.validarSolapamientoCampana`; test `solapamientoDePeriodosSeRechaza` |
| HU-44 | Campañas | Listar campañas | Muestra código, nombre e intervalo de fechas | 17 | `SQL_LISTAR_CAMPANAS` |
| HU-45 | Inscripciones | Inscribir un cliente en una campaña | La fecha debe estar dentro del periodo de la campaña; no repetir cliente+campaña | 24 | `Servicios.inscribirEnCampana`, `ReglasNegocio.validarInscripcionCampana`; test `inscripcionEnCampanaFueraDePeriodoSeRechaza` |
| HU-46 | Inscripciones | Inscribir al mismo cliente dos veces en la misma campaña | MySQL rechaza por `UNIQUE (id_cliente, id_campana)` | 24 | MySQL `uq_cliente_campana` |
| HU-47 | Campañas | Modificar o borrar una campaña con inscripciones | `ON DELETE RESTRICT`, y hay que validar solapamiento | — | **PENDIENTE** |

### I. Ventas y líneas de venta

| ID | Apartado | Historia | Criterios de aceptación / rechazos | Menú | Clases y métodos / estado |
|----|----------|----------|-----------------------------------|------|---------------------------|
| HU-48 | Ventas | Crear un ticket (`ABIERTA`) con estación, empleado y cliente opcional | `referencia_ticket` única; FKs a estación, empleado y cliente | 12 | `Servicios.crearVenta`, `GasolineraDAO.crearVenta` |
| HU-49 | Ventas | Añadir una línea de venta con cantidad y producto | Toma el precio actual del catálogo y lo **fija** en `precio_unitario_aplicado`; `importe_linea = cantidad × precio` (2 decimales); `numero_orden` único por ticket | 12 | `Servicios.anadirLineaVenta`, `GasolineraDAO.insertarLinea` |
| HU-50 | Ventas | Añadir una línea de producto RETIRADO o inexistente | **Rechazado** por `ReglasNegocio.validarProductoActivo` | 12 | `ReglasNegocio.validarProductoActivo` |
| HU-51 | Ventas | Ver un ticket completo con sus líneas y pagos | Reconstruye `Venta` con listas de `LineaVenta` y `Pago` sin duplicar objetos del JOIN | 15 | `Servicios.verTicket`, `GasolineraDAO.buscarVentaConDetalle`; test `mapeoObjetoRelacionalNoDuplicaLineasNiPagos` |
| HU-52 | Ventas | Anular una venta abierta sin pagos ni devoluciones | Pasa a `ANULADA`; **se rechaza** si ya tiene pagos o devoluciones | 23 | `Servicios.anularVenta`; test `anulacionDeVentaSoloSiNoTienePagosNiDevoluciones` |
| HU-53 | Ventas | Listar tickets y su estado | Muestra id, referencia, fecha y estado (`ABIERTA`, `PAGADA`, `ANULADA`) | 17 | `SQL_LISTAR_VENTAS` |

### J. Pagos

| ID | Apartado | Historia | Criterios de aceptación / rechazos | Menú | Clases y métodos / estado |
|----|----------|----------|-----------------------------------|------|---------------------------|
| HU-54 | Pagos | Registrar un pago de un ticket con medio (`EFECTIVO`, `TARJETA`, `BIZUM`, `VALE`) | `importe > 0`; bloquea la venta con `FOR UPDATE`; si la suma de pagos llega al total, la venta pasa a `PAGADA` | 13 | `Servicios.registrarPago`, `ReglasNegocio.validarSumaPagos`, `GasolineraDAO.insertarPago`, `actualizarEstadoVenta` |
| HU-55 | Pagos | Cobrar más de lo que suman las líneas del ticket | **Rechazado** por Java y por el trigger `trg_pago_no_excede_venta` | 13 | `ReglasNegocio.validarSumaPagos`, `02_triggers.sql`; test `sumaDePagosNoSuperaElTotalDelTicket` |
| HU-56 | Pagos | Cobrar un ticket `ANULADA` | **Rechazado** por Java y por el trigger | 23, 13 | `ReglasNegocio.validarSumaPagos`, `trg_pago_no_excede_venta` |
| HU-57 | Pagos | Consultar el resumen de un ticket (total, pagado, pendiente, estado) | Lo devuelve el procedimiento MySQL `sp_resumen_ticket` llamado con `CallableStatement` | 13, 15 | `Servicios.resumenTicketProcedimiento`; test `procedimientoAlmacenadoDevuelveResumenDelTicket` |
| HU-58 | Pagos | Pagar en varios pagos parciales hasta completar el ticket | Cada pago se acumula; al igualar el total el estado cambia a `PAGADA` | 13 | `Servicios.registrarPago`; test `sumaDePagosNoSuperaElTotalDelTicket` |

### K. Devoluciones

| ID | Apartado | Historia | Criterios de aceptación / rechazos | Menú | Clases y métodos / estado |
|----|----------|----------|-----------------------------------|------|---------------------------|
| HU-59 | Devoluciones | Localizar el ticket por su referencia/id y devolver parte de un producto comprado | Se busca la línea del ticket; el importe se calcula con `precio_unitario_aplicado` (precio cobrado, no el actual) | 14, 15 | `Servicios.verTicket`, `Servicios.registrarDevolucion`, `ReglasNegocio.validarDevolucionAcumulada` |
| HU-60 | Devoluciones | Registrar una devolución tras una anterior | Se suman las cantidades ya devueltas de la misma línea y se comprueba que queden unidades | 14 | `ReglasNegocio.validarDevolucionAcumulada`; test `devolucionesAcumuladasNoSuperanLaLinea` |
| HU-61 | Devoluciones | Intentar devolver más unidades de las que quedan pendientes en la línea | **Rechazado** por Java (`FOR UPDATE`) y por `trg_devolucion_no_excede_linea` | 14 | `ReglasNegocio.validarDevolucionAcumulada`, `02_triggers.sql` |
| HU-62 | Devoluciones | Intentar devolver un importe que supere el límite del empleado (`limite_devolucion`) | **Rechazado** sumando `importe_reintegrado` del empleado + nueva devolución | 14 | `ReglasNegocio.limiteDevolucionEmpleado` |
| HU-63 | Devoluciones | Dos ejecuciones simultáneas devuelven cada una 6 unidades de una línea con 10 pendientes | Solo se registra una (6 unidades); la otra se rechaza; el total respeta el límite | 16 | `Servicios.demoDevolucionesSimultaneas`; test `devolucionesSimultaneasSoloRegistranUna` |
| HU-64 | Devoluciones | Indicar si el producto devuelto es apto para reventa | `apta_reventa` solo 0 o 1 (`CHECK chk_apta_reventa`) | 14 | `GasolineraDAO.insertarDevolucion`, MySQL `chk_apta_reventa` |

### L. Incidencias

| ID | Apartado | Historia | Criterios de aceptación / rechazos | Menú | Clases y métodos / estado |
|----|----------|----------|-----------------------------------|------|---------------------------|
| HU-65 | Incidencias | Abrir una incidencia de una estación con responsable opcional | `referencia` única; estado inicial `ABIERTA`; FK a estación y empleado | 22 | `Servicios.abrirIncidencia`, `GasolineraDAO.insertarIncidencia` |
| HU-66 | Incidencias | Cambiar el estado (`ABIERTA`, `EN_CURSO`, `RESUELTA`, `CERRADA`) | Solo estados válidos (`CHECK chk_estado_incidencia`) | 22 | `Servicios.cambiarEstadoIncidencia`, `GasolineraDAO.actualizarEstadoIncidencia` |
| HU-67 | Incidencias | Listar incidencias y cerrar/borrar las resueltas | Listado implementado; baja **PENDIENTE** | 17 | `SQL_LISTAR_INCIDENCIAS` / **PENDIENTE** la baja |

### M. Conservación Fase 1 y demostraciones JDBC

| ID | Apartado | Historia | Criterios de aceptación / rechazos | Menú | Clases y métodos / estado |
|----|----------|----------|-----------------------------------|------|---------------------------|
| HU-68 | CSV/JSON | Migrar `clientes.csv` y `pagos_repostajes.csv` a `datos/*.json` y exportar desde SQLite | Conservado de la Fase 1: `Traductora` lee CSV de la raíz; `ExportadorSQLiteJSON` escribe JSON ordenado | Fase 1 (separada) | `Traductora`, `Almacenamiento_EN_CSV`, `ExportadorSQLiteJSON`; procedimiento en `README.md` |
| HU-69 | JDBC | Preparar la BD de pruebas separada y volver al estado inicial | `PrepararBD` ejecuta DDL + triggers + procedimiento + datos; sin credenciales en Git | `preparar_bd.bat` | `gasolinera.PrepararBD`, `ConexionMySQL` |
| HU-70 | JDBC | Demostrar COMMIT y ROLLBACK de una operación de varios pasos | Caso válido confirma producto + acuerdo; caso con `precio_compra < 0` falla y revierte todo | 18 | `Servicios.demoTransaccionCommitYRollback`; test `transaccionConFalloSinDejarDatosAMedias` |

---

## 3. Cinco casos de uso desarrollados

### CU-01 — Alta conjunta de producto y acuerdo de suministro (HU-29 / HU-38)

- **Actor:** Responsable de compras.
- **Precondiciones:** MySQL arrancado, BD `gasolinera_test` preparada, proveedor existente (ej. id 1).
- **Flujo principal:** Menú opción 2 → introduce referencia, descripción, precio, modalidad y datos del acuerdo → `Servicios.altaProductoConAcuerdo` abre conexión con `setAutoCommit(false)` → `ReglasNegocio.validarPositivo` para ambos precios → `GasolineraDAO.insertarProducto` → `GasolineraDAO.insertarAcuerdo` → `commit` → mensaje «Alta conjunta OK: producto X + acuerdo Y».
- **Alternativas y rechazos:** Precio <= 0 → `ReglaException` antes del INSERT. Modalidad mal especificada → `ReglaException`. `precio_compra < 0` → MySQL lanza error de `CHECK chk_precio_compra`, `Servicios.transaccion` ejecuta `rollback` y el producto tampoco queda creado (ver opción 18 y test `transaccionConFalloSinDejarDatosAMedias`).
- **Resultado:** Se crean las dos filas o ninguna. Clases: `Main`, `Servicios`, `ReglasNegocio`, `GasolineraDAO`.

### CU-02 — Cambio de precio y comprobación del disparador (HU-32 / HU-34)

- **Actor:** Jefe de estación.
- **Precondiciones:** Producto 1 (`PROD-95`) a 1.659 € con una entrada previa en `historial_precio`.
- **Flujo principal:** Menú opción 3 → id 1 y nuevo precio 1.719 → `Servicios.cambiarPrecio` (transacción) → `GasolineraDAO.cambiarPrecio` ejecuta `UPDATE producto SET precio_venta=?` → MySQL dispara `trg_historial_precio` (`BEFORE UPDATE`, solo si `OLD.precio_venta <> NEW.precio_venta`) → `GasolineraDAO.listarHistorial` devuelve la nueva fila con producto, 1.659 → 1.719 y `NOW()` → `commit` → se muestra el registro creado.
- **Alternativas:** Guardar 1.719 otra vez o cambiar solo `descripcion` → historial intacto (opción 4, `sql/05_comprobaciones.sql`, test `triggerHistorialPrecioYNoDuplicados`). Opción 5: cambio seguido de `ROLLBACK` → vuelven el precio y la fila del historial (test `rollbackReviertePrecioEHistorial`). Ticket 1 sigue con `1.659` cobrado (test `ticketAnteriorConservaElPrecioCobrado`).
- **Resultado:** El historial refleja solo cambios reales de precio y respeta las transacciones.

### CU-03 — Registro de pagos y control de la suma (HU-54 / HU-55 / HU-57)

- **Actor:** Cajero.
- **Precondiciones:** Ticket en `ABIERTA` o `PAGADA` con líneas; se conoce su total.
- **Flujo principal:** Menú opción 13 → muestra `sp_resumen_ticket` → usuario introduce importe y medio → `Servicios.registrarPago` (transacción) → `ReglasNegocio.validarSumaPagos` bloquea la fila de `venta` con `SELECT ... FOR UPDATE`, suma `importe_linea` y `pago.importe` → `GasolineraDAO.insertarPago` (el trigger `trg_pago_no_excede_venta` vuelve a comprobarlo) → si `pagado == total`, `GasolineraDAO.actualizarEstadoVenta(..., 'PAGADA')` → `commit`.
- **Alternativas y rechazos:** Importe que supera el pendiente → `RECHAZADO: Pago rechazado: ya pagado ... supera el total del ticket`. Venta `ANULADA` → rechazada por Java y por el trigger.
- **Resultado:** El total pagado nunca supera el total del ticket; el procedimiento devuelve el pendiente correcto.

### CU-04 — Devolución de parte de lo comprado en un ticket (HU-59 / HU-60 / HU-61)

- **Actor:** Cajero con función `CAJERO` (límite de devolución 150 €).
- **Precondiciones:** Cliente compra varios productos (ticket 1: 40 L de gasolina 95 + 1 garrafa de aceite); más tarde quiere devolver parte.
- **Flujo principal:** Menú opción 15 localiza el ticket por `id` y muestra líneas con `precio_unitario_aplicado` → opción 14 introduce `id_linea_venta`, empleado, cantidad y motivo → `Servicios.registrarDevolucion` (transacción) → `ReglasNegocio.validarDevolucionAcumulada` bloquea `linea_venta` con `FOR UPDATE`, suma `cantidad_devuelta` e `importe_reintegrado` previos, comprueba el límite del empleado y calcula el reintegro con el **precio cobrado en la línea** → `GasolineraDAO.insertarDevolucion` (trigger `trg_devolucion_no_excede_linea` de refuerzo) → `commit` → «Devolución X registrada: ... unidades por ... €».
- **Alternativas y rechazos:** Si tras una primera devolución intenta devolver más unidades de las que le quedan → `RECHAZADO: Devolución rechazada: ya se devolvieron ... de ... unidades`. Si supera el límite del empleado → mensaje de límite.
- **Resultado:** Queda registrada solo la devolución válida y el importe respeta el precio del ticket original.

### CU-05 — Devoluciones simultáneas desde dos ejecuciones (HU-63)

- **Actor:** Dos cajeros trabajando a la vez (simulado con dos hilos y dos conexiones independientes).
- **Precondiciones:** Una línea con 10 unidades pendientes de devolución.
- **Flujo principal:** Menú opción 16 (o test `devolucionesSimultaneasSoloRegistranUna`) crea ticket + línea, lanza dos transacciones a la vez pidiendo 6 unidades cada una → ambas llaman a `ReglasNegocio.validarDevolucionAcumulada(..., bloquearFila=true)` → `SELECT ... FOR UPDATE` sobre la misma `linea_venta` serializa: la primera bloquea, inserta y hace `commit`; la segunda espera, lee el estado ya actualizado y ve `6 + 6 > 10` → `ReglaException` → `rollback`.
- **Alternativas:** Incluso si se saltara Java, `trg_devolucion_no_excede_linea` bloquearía el INSERT en MySQL.
- **Resultado:** Solo se registra una devolución (6 unidades); el total devuelto en MySQL es 6.000 ≤ 10.000.

---

## 4. Requisitos JDBC del apartado 3 del PDF

| # | Requisito | Dónde se demuestra | Explicación breve |
|---|-----------|--------------------|-------------------|
| 1 | Conexión (RA2.a, c, d) | `ConexionMySQL.java`, `config.properties.example` | **API JDBC** = interfaces estándar (`DriverManager`, `Connection`, `PreparedStatement`, `ResultSet`, `CallableStatement`). **Controlador** = `mysql-connector-j-26.7.0.jar` (`com.mysql.cj.jdbc.Driver`), elegido porque es el oficial de MySQL 8 y soporta transacciones, `CallableStatement` y `SIGNAL`. **Protocolo** = MySQL wire protocol sobre TCP (3306). Ventaja del conector: cambiar de BD/versión sin reescribir el código JDBC; limitación: acoplamiento a las extensiones del motor (p. ej. `SIGNAL` o `DELIMITER`) y obligación de mantener el `.jar` sincronizado con la versión del servidor. |
| 2 | Definición de datos (RA2.e) | `PrepararBD.java`, `fase2/sql/01_esquema.sql` | Utilidad Java separada que crea `gasolinera_test` si no existe y ejecuta DDL + triggers + procedimiento + datos. Para volver al estado inicial se vuelve a ejecutar `preparar_bd.bat` (los scripts empiezan con `DROP ... IF EXISTS`). Las credenciales no están en Git. |
| 3 | Relacional → Java (RA2.g, h) | `GasolineraDAO.buscarVentaConDetalle` | Una consulta con `LEFT JOIN linea_venta/producto/pago` devuelve una fila por cada combinación línea×pago, repitiendo datos de la venta y del pago. Se resuelve con `Map<Integer, LineaVenta>` y `Map<Integer, Pago>` indexados por id y se vuelcan sus valores a `Venta`, así no se duplica ningún objeto. Dificultad: el modelo relacional usa tablas y claves foráneas, Java usa objetos y listas en memoria (desfase objeto-relacional). Test: `mapeoObjetoRelacionalNoDuplicaLineasNiPagos` (2 líneas, 1 pago). |
| 4 | Operaciones y recursos (RA2.f, h, i) | `GasolineraDAO.java`, `Servicios.java` | Todos los valores van con `?` y `ps.setXXX(...)` (`PreparedStatement`), se procesa `ResultSet` y todo va en `try-with-resources` (`Connection`, `PreparedStatement`, `ResultSet`, `Statement`, `CallableStatement`), así se cierra incluso si hay excepción. |
| 5 | Transacciones (RA2.j) | `Servicios.transaccion`, `demoTransaccionCommitYRollback` | `setAutoCommit(false)` → varias llamadas al DAO → `commit()`, o `rollback()` en `catch`. Demo en opción 18: (1) producto + acuerdo válidos → `COMMIT`; (2) se repite con `precio_compra = -1` (incumple `CHECK chk_precio_compra` después de insertar el producto) → `ROLLBACK` y el número de productos no cambia. Reproducible en BD de pruebas con `pruebas.bat` (test `transaccionConFalloSinDejarDatosAMedias`) y en `sql/05_comprobaciones.sql`. |
| 6 | Procedimiento almacenado (RA2.k) | `fase2/sql/03_procedimiento.sql`, `Servicios.resumenTicketProcedimiento` | `sp_resumen_ticket(id_venta, OUT total_lineas, OUT total_pagos, OUT pendiente, OUT estado)` calcula lo que debe el ticket antes de cobrar/cerrar. Se llama con `CallableStatement` (`{CALL sp_resumen_ticket(?,?,?,?,?)}`) y `registerOutParameter`. Accesible desde el menú en las opciones 13 y 15. |
| 7 | Disparadores (RA2.e, f, h, j) | `fase2/sql/02_triggers.sql`, `sql/05_comprobaciones.sql`, tests de trigger | `trg_historial_precio` (Fase 1) se comprueba: cambio desde menú 3 y desde herramienta SQL, producto/ambos precios/fecha-hora, mismo precio y solo descripción dejan el historial intacto, cambio + `ROLLBACK` revierte precio e historial (menú 5), ticket anterior conserva `1.659`. Además `trg_pago_no_excede_venta` y `trg_devolucion_no_excede_linea` refuerzan los controles pendientes de la Fase 1 con `SIGNAL SQLSTATE '45000'`. |

---

## 5. Matriz: qué controla MySQL y qué controla Java

| Control | MySQL | Java | Detalle |
|---------|-------|------|---------|
| Claves primarias, `UNIQUE`, `FOREIGN KEY` | ✔ | mensaje amable | `UNIQUE` de códigos, FKs con `RESTRICT` / `SET NULL` / `CASCADE` |
| `CHECK` de dominio (precios > 0, estados, modalidad, fechas) | ✔ | validación previa | MySQL 8.0.16+ aplica los `CHECK`; Java valida antes para mensajes claros |
| Historial automático de precios | ✔ (`trg_historial_precio`) | llama al `UPDATE` | Solo si el precio cambia; se revierte con `ROLLBACK` |
| Suma de pagos ≤ total del ticket | ✔ (`trg_pago_no_excede_venta`) | ✔ `validarSumaPagos` + `FOR UPDATE` | Java bloquea la venta para simultaneidad; trigger es la última barrera |
| Devoluciones acumuladas ≤ línea | ✔ (`trg_devolucion_no_excede_linea`) | ✔ `validarDevolucionAcumulada` + `FOR UPDATE` | Java calcula el importe con el precio cobrado y bloquea la línea |
| Límite de devolución del empleado | — | ✔ `limiteDevolucionEmpleado` | Regla de negocio con `asignacion_funcion.limite_devolucion` |
| Alta conjunta estación+config y producto+acuerdo | — (FK/UNIQUE) | ✔ `Servicios` + transacción | Varios INSERT confirmados juntos |
| Baja del último surtidor / último acuerdo | — (solo FK) | ✔ `ReglasNegocio` | Requiere contar filas relacionadas antes de borrar |
| Ciclos de supervisión | — (solo FK) | ✔ `validarCicloSupervision` | Recorrido de la cadena de supervisores |
| Solapamiento de periodos (funciones, campañas, inscripciones) | parcial (`CHECK` de orden de fechas) | ✔ `validarSolapamiento*` | Comparación de intervalos con fecha de fin nula |
| Precio UNITARIO congelado en la línea de venta | ✔ (`linea_venta.precio_unitario_aplicado`) | ✔ `anadirLineaVenta` | Ticket anterior no cambia si luego cambia el catálogo |

---

## 6. Seguimiento de las mejoras de la Fase 1

El detalle (ID, dónde, cómo comprobarlo y resultado) está en `CONTEXT2.md` apartado 2, tabla M1–M9. Resumen: altas conjuntas, último surtidor, último acuerdo, ciclos de supervisión, solapamiento de periodos, suma de pagos, devoluciones acumuladas y simultáneas, y trigger de historial con rollback. Además se añadieron 17 tests JUnit de integración (extra opcional de 1,5 puntos).

**Pendientes declarados:** ejecutar las pruebas y la interfaz contra un servidor MySQL real (en este equipo no hay MySQL arrancado), subir el proyecto a Git y entregar el hash del commit, y (si se quiere) los puntos C9/C12 de la Fase 1 antigua. Los dos extras opcionales ya están implementados (ver apartado 9).

---

## 7. Comprobar las dos alternativas de CSV y JSON con los datos anteriores

Los archivos de la Fase 1 se conservan sin modificar. En la raíz se han dejado `clientes.csv` y `pagos_repostajes.csv` como datos de ejemplo.

1. **CSV → JSON al arrancar:** borrar `datos/clientes.json` y `datos/pagos.json`, compilar `src/*.java` y `src/model/*.java`, ejecutar `Main` (Fase 1) y elegir `1` cuando pregunte «¿Hay ficheros CSV que migrar?». `Traductora` usa `Almacenamiento_EN_CSV` y `AlmacenamientoJSON` y genera ambos JSON en `datos/`, informando del número de clientes y pagos migrados.
2. **SQLite → DAO → JSON:** ejecutar `sql/EjecutarScripts.java` sobre `gasolinera.db` para crear el esquema completo, y después `ExportadorSQLiteJSON`: los DAO SQLite leen las tablas y `AlmacenamientoJSONMasivo` sobrescribe `datos/clientes.json` y `datos/pagos.json` ordenados.

Comandos exactos en `README.md` apartado 4.

---

## 8. Cómo explicar una operación en la defensa (ejemplo: devolución)

1. **Opción del menú:** 14 (`Main.ejecutar`, lee id de línea, empleado, cantidad y motivo con un único `Scanner`).
2. **Servicio:** `Servicios.registrarDevolucion` abre `Connection`, hace `setAutoCommit(false)` y llama a `ReglasNegocio`.
3. **Regla:** `ReglasNegocio.validarDevolucionAcumulada` hace `SELECT cantidad, importe_linea, precio_unitario_aplicado FROM linea_venta WHERE id=? FOR UPDATE` (bloqueo para que dos cajeros no pasen a la vez), suma devoluciones anteriores de esa línea, comprueba el límite del empleado y calcula `importe = cantidad × precio_unitario_aplicado` con `BigDecimal`.
4. **DAO:** `GasolineraDAO.insertarDevolucion` ejecuta el `INSERT` con `PreparedStatement` dentro de `try-with-resources`.
5. **MySQL:** el trigger `trg_devolucion_no_excede_linea` vuelve a comprobar el límite y lanza `SIGNAL` si se excede.
6. **Cierre:** `Servicios.transaccion` hace `commit` (o `rollback` si hubo `ReglaException`/`SQLException`) y `Main` imprime «Devolución X registrada...» o «RECHAZADO: ...».

La misma ruta (opción → Servicios → ReglasNegocio → DAO → MySQL → mensaje) sirve para cualquier otra operación del menú.

---

## 9. Extras opcionales

- **JUnit 4 (1,5 puntos): implementado.** `PruebasIntegracion` tiene 17 pruebas de integración contra `gasolinera_test`; `@Before` reinicia la BD antes de cada prueba para que sean independientes del orden. Incluye operaciones válidas y rechazadas, triggers, rollback y concurrencia. Se ejecuta con `fase2/pruebas.bat`.
- **Interfaz gráfica Swing (1 punto): implementada.** `fase2/src/gasolinera/VentanaGasolinera.java` añade una ventana con 4 pestañas (*Catálogo y precios*, *Tickets y pagos*, *Devoluciones*, *Gestión y demos*) que llama exactamente a los mismos métodos de `Servicios`, `ReglasNegocio` y `GasolineraDAO` que el menú: sin SQL ni reglas duplicadas. Muestra resultados en un área de texto y los rechazos con `JOptionPane`. Se abre con `fase2/interfaz_swing.bat`. Los dos extras están así completos (máximo 12,5 puntos si se demuestran los requisitos de la Fase 2).

> Los pendientes que quedan no son de código del proyecto: arrancar MySQL para ejecutar pruebas y menú, hacer el commit y subir el hash, y (opcional) limpiar los dos detalles antiguos C9/C12 de la Fase 1 documentados en `CONTEXT2.md`.
