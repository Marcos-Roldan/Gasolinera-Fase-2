# AGENTS.md — Gasolinera Fase 2 (MySQL + JDBC)

## OBJETIVO

Hacer el caso práctico de **Gasolinera con MySQL — Fase 2 (2º DAM, RA2)**: desde un menú de terminal reproducir los escenarios de negocio de la Fase 1 sin ejecutar SQL a mano, usando Java + JDBC sobre MySQL, con DAO, servicios, reglas de negocio reutilizables, transacciones, procedimiento almacenado y triggers.

Se **conserva intacto** el trabajo de la Fase 1 (SQLite, JSON y CSV) en la raíz. Todo lo nuevo de la Fase 2 está en `fase2/`.

## INSTRUCCIONES

1. Cargo y dejo configurado el conector de MySQL (`fase2/lib/mysql-connector-j-26.7.0.jar`) **sin guardar credenciales en Git**: copio `fase2/config/config.properties.example` a `fase2/config/config.properties` (ignorado por `.gitignore`) o uso las variables `DB_URL`, `DB_USER` y `DB_PASSWORD`.
2. Preparo la base de datos de pruebas separada ejecutando `fase2/preparar_bd.bat` (`gasolinera.PrepararBD`). Ese mismo comando vuelve a dejar la BD en su estado inicial cuando haga falta.
3. Arranco el menú con `fase2/ejecutar_app.bat` (`gasolinera.Main`) y compruebo los escenarios desde las opciones 1–24.
4. Ejecuto la batería JUnit con `fase2/pruebas.bat` (`gasolinera.PruebasIntegracion`) para verificar reglas, triggers, transacciones y concurrencia, y puedo abrir la interfaz Swing con `fase2/interfaz_swing.bat` (`gasolinera.VentanaGasolinera`), que reutiliza los mismos servicios.
5. Ante cualquier duda o contradicción entre documentación y código, me lo pregunto o lo corrijo, y dejo constancia en `CONTEXT2.md`.

## ENTORNO DE DESARROLLO

- Lenguaje: Java 21 o superior (compilado con JDK 25).
- Base de datos de la Fase 2: **MySQL 8.0.16+** (necesario para que se apliquen los `CHECK`), BD de pruebas `gasolinera_test` por defecto.
- Conector: `fase2/lib/mysql-connector-j-26.7.0.jar`. Pruebas: `junit-4.13.2.jar` + `hamcrest-core-1.3.jar`.
- IDE: IntelliJ IDEA o terminal de Windows (los `.bat` compilan y lanzan todo).
- Fase 1 (conservada): SQLite `gasolinera.db`, `sqlite-jdbc-3.45.1.0.jar`, ficheros JSON/CSV. El `slf4j-api-2.0.13.jar` es opcional para logging; **no** es obligatorio para que arranque el driver (corrección registrada en `CONTEXT2.md`).

## ARQUITECTURA (CAPAS)

```
Main (menú)  ->  Servicios (lógica + transacciones)  ->  ReglasNegocio (reglas reutilizables)
                                                    ->  GasolineraDAO (único código JDBC)  ->  MySQL
```

- `Main`: solo recoge datos y muestra resultados. Un único `Scanner`.
- `Servicios`: coordina varias operaciones en una transacción (`commit`/`rollback`), llama al procedimiento almacenado y ejecuta las demostraciones del enunciado.
- `ReglasNegocio`: una única implementación por regla (último surtidor, último acuerdo, ciclos de supervisión, solapamiento de periodos, suma de pagos, devoluciones acumuladas y límite por empleado).
- `GasolineraDAO`: todo el SQL con `PreparedStatement` y `try-with-resources`; la `Connection` la recibe de `Servicios`.
- `PrepararBD`: utilidad Java que ejecuta los scripts DDL y deja la BD de pruebas en su estado inicial.

## PERMISOS

- Leer, escribir y ejecutar archivos del proyecto y conectarme a la BD de pruebas de MySQL.
- Acceso a datos **solo a través del DAO**; el menú y las reglas no ejecutan SQL.
- No guardar contraseñas en Git ni modificar `config.properties` en el repositorio.
- No borrar ni reescribir las clases/scripts originales de la Fase 1 sin preguntar.

## DECISIONES CORREGIDAS (preguntas y respuestas)

1. **Motor de la Fase 2:** MySQL, no SQLite. SQLite queda como trabajo de la Fase 1 y se conserva para las funcionalidades JSON/CSV.
2. **Conexión:** en la Fase 2 cada transacción abre su `Connection` con `try-with-resources` (necesario para probar concurrencia con dos conexiones independientes); en la Fase 1 se mantuvo `ConexionUnica` para no borrar código previo.
3. **Dónde viven los controles:** MySQL aporta `PRIMARY KEY`, `UNIQUE`, `FOREIGN KEY`, `CHECK` y los triggers (`trg_historial_precio`, `trg_pago_no_excede_venta`, `trg_devolucion_no_excede_linea`); Java aporta las reglas con mensajes claros, el bloqueo `SELECT ... FOR UPDATE` para simultaneidad y la coordinación de altas conjuntas. Matriz completa en `MEMORIA.md`.
4. **Procedimiento almacenado:** `sp_resumen_ticket` devuelve total de líneas, total pagado, pendiente y estado de un ticket; se llama con `CallableStatement` desde la opción 15.

## DOCUMENTACIÓN Y TRATO

- `AGENTS.md` manda; `CONTEXT.md` explica la estructura; `CONTEXT2.md` registra correcciones y mejoras; `style.md` resume el estilo; `MEMORIA.md` contiene el catálogo de historias, 5 casos de uso y la comprobación de los requisitos JDBC. Están en la raíz de `GasolineraFase2/`.
- Si digo «no hagas nada» o «deshaz lo hecho», revierto mis cambios y espero confirmación antes de continuar.
- Cuando pida documentación, suelo dictar yo el contenido: añado solo lo que falte para entender, sin reescribir lo que ya está bien.
- Al terminar digo qué he tocado y qué queda pendiente.
