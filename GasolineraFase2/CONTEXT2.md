# CONTEXT2 — Correcciones aplicadas, mejoras y estado real

Aquí queda escrito: qué contradicciones había entre la documentación y el código, qué se ha corregido, qué mejoras de la Fase 1 se han incorporado a la Fase 2, qué decisiones se tomaron y qué queda pendiente.

## 1. Correcciones detectadas (documentación ↔ código ↔ enunciado)

| ID | Problema detectado | Corrección aplicada |
|----|--------------------|---------------------|
| C1 | El enunciado del PDF pide **MySQL + JDBC**; toda la documentación y el código de la raíz hablaban de SQLite/JSON. | Se crea `fase2/` con esquema, triggers, procedimiento, datos y aplicación MySQL. La Fase 1 se conserva sin tocar. |
| C2 | `AGENTS.md` decía que `slf4j-api` era **obligatorio** para que arrancara el driver SQLite. No lo es: `sqlite-jdbc` lo usa solo si está para logging. | Corregido en `AGENTS.md` y `CONTEXT.md`. Para MySQL el controlador es `fase2/lib/mysql-connector-j-26.7.0.jar`. |
| C3 | Los documentos situaban la raíz en `RA2-JDBC/`; la carpeta real es `GasolineraFase2/`. | Corregido en los cinco `.md` de la raíz. |
| C4 | `CONTEXT.md` describía `Conexion.java` como «abre/cierra en cada llamada, por lo que esperas menos y hay menos carga». Es al revés: abrir y cerrar en cada consulta añade coste. | Corregido: `Conexion` abre una conexión por llamada (más coste); `ConexionUnica` reutiliza una sola. |
| C5 | `CONTEXT.md` llamaba a `ClienteDAO`/`PagosDAO` «DAO de JSON» y ponía «Escritura/escritura JSON» en `AlmacenamientoJSONMasivo`. | Corregido: los DAO antiguos trabajan con ficheros JSON, los `…DAOSQLite` con SQLite y `AlmacenamientoJSONMasivo` solo escribe JSON ordenado. |
| C6 | `src/model/Cliente.java` tiene `matricula`, pero `sql/01_esquema.sql` define `cliente(id, codigo_cliente, nombre, telefono, email)`. | Se documenta la divergencia histórica de la Fase 1 y se usa el esquema SQL en la Fase 2 (sin borrar el modelo antiguo). |
| C7 | `sql/01_esquema.sql` (Fase 1) declaraba `precio_venta NUMERIC(10,2)` pero `03_datos.sql` insertaba `1.659` (3 decimales). MySQL habría redondeado a `1.66`. | En `fase2/sql/01_esquema.sql` los precios de producto, historial y compra son `DECIMAL(10,3)`; los importes siguen en `DECIMAL(10,2)`. |
| C8 | `style.md` tenía comillas invertidas rotas (`AGENTS.md` -> sin `` ` `` inicial) y faltas de ortografía («organizació», «confrimar», «gurdan», «dond», «consulas», «AlmacenaminetoJSON»). | Texto limpiado y adaptado a la Fase 2. |
| C9 | Fase 1 pendiente: `ClienteDAO.AltaCliente` borra `clientes.json` si el usuario rechaza la confirmación; `PagosDAO.MostrarPagoMaximo` y `TotalRecaudado` llaman a `get(0)` con lista vacía; `Almacenamiento` declara `cargarCliente()`/`cargarPago()` sin uso y `cargarPago()` devuelve `List<Cliente>`; `MigraCSVToJson.almacenamientoJSONCliente()` está vacío; `AlmacenamientoJSON` parsea JSON a mano. | Se dejan constancia como **pendientes de la Fase 1** (no se reescriben clases antiguas sin permiso; la Fase 2 no depende de ellas). |
| C10 | `Traductora` lee los CSV desde la raíz (`clientes.csv`, `pagos_repostajes.csv`), no desde `datos/`. | Se añaden ambos CSV de ejemplo en la raíz y se documenta en `README.md`. |
| C11 | `gasolinera.db` solo contiene `clientes(id, nombre)` y está vacía; el esquema completo de `sql/01_esquema.sql` requiere lanzar `sql/EjecutarScripts.java`. | Se aclara en `CONTEXT.md`. La Fase 2 usa una BD separada (`gasolinera_test`) preparada por `PrepararBD`. |
| C12 | `src/PruebaModelo.java` construye `new Cliente(1, "CLI-001", "Ana Pérez", "600111222")` desplazando los campos del modelo. | Pendiente de la Fase 1, registrado aquí. |
| C13 | Varios `Scanner` sobre `System.in` en la Fase 1 (`Main`, `ClienteDAO`, `PagosDAO`, `Traductora`) compiten por el mismo buffer. | En la Fase 2 `Main` usa un único `Scanner` compartido. |

## 2. Mejoras de la Fase 1 incorporadas en la Fase 2

Para cada mejora: identificador, dónde está el cambio, cómo comprobarlo y resultado.

| ID | Mejora | Dónde está | Cómo comprobarlo | Resultado observado |
|----|--------|-----------|------------------|---------------------|
| M1 | **Altas conjuntas** en una transacción: estación + configuración y producto + acuerdo. | `Servicios.altaEstacionConConfiguracion`, `Servicios.altaProductoConAcuerdo` | Menú 2 y 6; test `altaConjuntaCreaEstacionYConfiguracion` y `transaccionConFalloSinDejarDatosAMedias` | Compilado y verificado por código; **pendiente de ejecutar contra MySQL real** (no hay servidor MySQL en este equipo al preparar la entrega). |
| M2 | **Baja del último surtidor** de una estación rechazada. | `ReglasNegocio.validarBajaUltimoSurtidor`, menú 7 | Menú 7 (borrar surtidor 2 y luego intentar borrar el 1); test `bajaDelUltimoSurtidorSeRechaza` | Ídem (pendiente de ejecución en MySQL). |
| M3 | **Baja del último acuerdo** de un proveedor o de un producto rechazada. | `ReglasNegocio.validarBajaUltimoAcuerdo`, menú 10 | Menú 10 (intentar borrar acuerdo 1); test `bajaDelUltimoAcuerdoSeRechaza` | Ídem. |
| M4 | **Ciclos de supervisión** (y auto-supervisión) rechazados. | `ReglasNegocio.validarCicloSupervision`, menú 8 | Menú 8 (asignar supervisor 2 al empleado 1); test `cicloDeSupervisionSeRechaza` | Ídem. |
| M5 | **Solapamiento de periodos** en funciones y campañas rechazado. | `ReglasNegocio.validarSolapamientoFuncion`, `validarSolapamientoCampana`, menús 9 y 11 | Menú 9 y 11; test `solapamientoDePeriodosSeRechaza` | Ídem. |
| M6 | **Suma de pagos** nunca supera el total de líneas del ticket. | `ReglasNegocio.validarSumaPagos` + trigger `trg_pago_no_excede_venta`, menú 13 | Menú 13 (intentar cobrar 0.01 € más en ticket 1); test `sumaDePagosNoSuperaElTotalDelTicket` | Ídem. |
| M7 | **Devoluciones acumuladas** no superan las unidades/importe de la línea ni el límite del empleado. | `ReglasNegocio.validarDevolucionAcumulada` + trigger `trg_devolucion_no_excede_linea`, menú 14 | Menú 14 (devolver más de lo que queda en la línea 2); test `devolucionesAcumuladasNoSuperanLaLinea` | Ídem. |
| M8 | **Devoluciones simultáneas** desde dos conexiones: se registra una y se rechaza la otra. | `SELECT ... FOR UPDATE` en `ReglasNegocio` + trigger MySQL; menú 16 | Menú 16 y test `devolucionesSimultaneasSoloRegistranUna` | Ídem. |
| M9 | **Trigger `trg_historial_precio`** trasladado a MySQL: mismo precio o solo descripción no añaden fila; cambio seguido de rollback revierte precio e historial; ticket anterior conserva el precio cobrado. | `fase2/sql/02_triggers.sql`, `Servicios.cambiarPrecio`, `cambiarPrecioConRollbackDemo`, menús 3, 4 y 5 | Menús 3, 4 y 5; `sql/05_comprobaciones.sql`; tests de trigger, rollback y precio histórico | Ídem. |

> Nota de honestidad: el código Java **compila sin errores** y los scripts se han revisado, pero en este equipo no hay servidor MySQL en ejecución (puerto 3306 cerrado y Docker apagado), así que los resultados "observados" se rellenan al ejecutar `fase2/pruebas.bat` contra MySQL. No se inventan resultados.

## 3. Decisiones del análisis (grill-with-docs / preguntas y respuestas)

1. **¿SQLite o MySQL?** La Fase 2 exige MySQL; se mantiene la Fase 1 en SQLite para no perder CSV/JSON ni trabajo anterior.
2. **¿Dónde se guardan las credenciales?** En `fase2/config/config.properties` (ignorado por Git) o en variables de entorno; nunca en el código ni en `config.properties.example`.
3. **¿Qué controla MySQL y qué Java?** Ver matriz en `MEMORIA.md` apartado 5: MySQL garantiza integridad y dispara historial; Java valida con mensajes comprensibles, bloquea filas con `FOR UPDATE` y coordina transacciones.
4. **¿Qué procedimiento almacenado?** `sp_resumen_ticket`: cálculo real que necesita la gasolinera antes de cerrar/cobrar un ticket; se invoca con `CallableStatement` en el menú 15.
5. **¿Cómo probar sin ensuciar datos?** BD separada `gasolinera_test` y `PrepararBD` reinicia esquema + datos antes de cada test JUnit (`@Before`).

## 4. Qué queda pendiente

1. **Ejecutar `fase2/preparar_bd.bat`, `fase2/ejecutar_app.bat` y `fase2/pruebas.bat` con un servidor MySQL 8.0.16+ arrancado** y anotar los resultados reales en la tabla M1–M9.
2. Crear el repositorio Git (esta carpeta todavía no lo es), hacer commit del proyecto y subir el **hash del commit** a la aula virtual (según apartado 7 del PDF).
3. Repasar los pendientes de la Fase 1 (C9, C12) si se quiere limpiar también el código antiguo.
4. Los **dos extras opcionales están implementados**: pruebas automatizadas JUnit 4 (1,5 puntos, 17 tests) e **interfaz gráfica Swing** (1 punto, `VentanaGasolinera` con 4 pestañas que reutiliza `Servicios`). Queda ejecutarlos contra MySQL real para anotar los resultados y valorar la cobertura funcional de la interfaz.

## 5. Orden recomendado de ejecución

1. Copiar `fase2/config/config.properties.example` a `fase2/config/config.properties` y rellenar usuario/contraseña.
2. `fase2\preparar_bd.bat` → crea `gasolinera_test` con esquema, triggers, procedimiento y datos.
3. `fase2\pruebas.bat` → ejecuta los 17 tests JUnit sobre esa BD de pruebas.
4. `fase2\ejecutar_app.bat` → menú para demostrar los escenarios y las demos 16 y 18; `fase2\interfaz_swing.bat` → misma funcionalidad en ventana Swing.
5. Para volver al estado inicial en cualquier momento: repetir el paso 2.
