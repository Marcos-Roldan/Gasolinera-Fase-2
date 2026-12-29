# CONTEXT.md — Estructura real del proyecto

Ruta real del proyecto: `C:\2DAM\AccesoDatos\Acceso_Datos_Gasolinera\GasolineraFase2` (la documentación antigua decía `RA2-JDBC/`, corregido).

## Estructura del proyecto

```
GasolineraFase2/
├── AGENTS.md, CONTEXT.md, CONTEXT2.md, style.md, README.md, MEMORIA.md, .gitignore
├── gasolinera.db, identifier.sqlite          # Fase 1 (SQLite)
├── sqlite-jdbc-3.45.1.0.jar, slf4j-api-2.0.13.jar
├── Conexiones_BBDD.iml                       # Módulo IntelliJ
├── clientes.csv, pagos_repostajes.csv        # Datos CSV de ejemplo (Fase 1, se leen desde la raíz)
├── sql/                                      # Fase 1 (SQLite, sin modificar)
│   ├── 01_esquema.sql, 02_triggers.sql, 03_datos.sql, 04_comprobaciones.sql
│   └── EjecutarScripts.java
├── datos/clientes.json, datos/pagos.json     # Fase 1 (JSON)
├── src/                                      # Fase 1 (menú JSON, DAO SQLite, almacenamiento JSON/CSV)
│   ├── Main.java, Conexion.java, ConexionUnica.java
│   ├── ClienteDAO.java, ClienteDAOSQLite.java, PagosDAO.java, PagosDAOSQLite.java
│   ├── ExportadorSQLiteJSON.java, Traductora.java, Almacenamiento*.java, ...
│   └── model/                                # Modelos de la Fase 1 (planos, sin subpaquetes)
└── fase2/                                    # FASE 2 (MySQL + JDBC) — trabajo nuevo
    ├── preparar_bd.bat, ejecutar_app.bat, pruebas.bat, interfaz_swing.bat
    ├── config/config.properties.example      # Plantilla sin credenciales
    ├── lib/                                  # mysql-connector-j, junit, hamcrest
    ├── sql/
    │   ├── 01_esquema.sql                    # DDL MySQL (18 tablas InnoDB)
    │   ├── 02_triggers.sql                   # trg_historial_precio + 2 triggers de control
    │   ├── 03_procedimiento.sql              # sp_resumen_ticket
    │   ├── 04_datos.sql                      # Datos de prueba (los de la Fase 1)
    │   └── 05_comprobaciones.sql             # Consultas, pruebas de trigger y errores deliberados
    └── src/gasolinera/
        ├── Main.java                         # Menú de terminal (opciones 1–24)
        ├── ConexionMySQL.java                # Configuración y apertura JDBC
        ├── PrepararBD.java                   # Utilidad DDL: deja la BD en estado inicial
        ├── GasolineraDAO.java                # Todo el SQL (PreparedStatement + try-with-resources)
        ├── ReglasNegocio.java                # Reglas reutilizables + FOR UPDATE
        ├── ReglaException.java               # Rechazos con mensaje para el usuario
        ├── Servicios.java                    # Lógica de negocio, transacciones y demos del PDF
        ├── VentanaGasolinera.java            # Interfaz Swing (4 pestañas, reutiliza Servicios)
        ├── PruebasIntegracion.java           # JUnit 4 sobre la BD de pruebas
        └── modelo/                           # Producto, Venta, LineaVenta, Pago, HistorialPrecio
```

## Capas de la Fase 2

- **Base de datos:** `gasolinera_test` en MySQL, creada por `fase2/PrepararBD.java` a partir de `fase2/sql/01_esquema.sql`…`04_datos.sql`.
- **Persistencia:** `GasolineraDAO` es el único sitio con SQL. Recibe la `Connection` del servicio, usa `PreparedStatement` y try-with-resources, y reconstruye una `Venta` con sus líneas y pagos desde varias filas usando `Map` por id (`buscarVentaConDetalle`).
- **Reglas:** `ReglasNegocio` concentra cada control en un único método para no duplicar lógica.
- **Servicios:** `Servicios` abre la conexión, desactiva `autocommit`, ejecuta DAO + reglas, hace `commit` o `rollback` y devuelve el resultado al menú.
- **Interfaz:** dos vistas sobre los mismos servicios: `Main` (menú de terminal con un único `Scanner`) y `VentanaGasolinera` (interfaz Swing con 4 pestañas). Ambas muestran los mensajes o los rechazos (`ReglaException`) sin contener SQL ni reglas de negocio.

## Capas de la Fase 1 (conservadas)

- `gasolinera.db` + `sql/` (scripts SQLite): esquema completo solo tras ejecutar `sql/EjecutarScripts.java`. Estado actual de la BD: únicamente `clientes(id, nombre)` y vacía (`CONEXIÓN` original la crea así).
- Almacenamiento: `Almacenamiento` (interfaz), `AlmacenamientoJSON`, `AlmacenamientoJSONMasivo`, `Almacenamiento_EN_CSV`; `Traductora` migra `clientes.csv` / `pagos_repostajes.csv` (raíz) a `datos/*.json`.
- `ExportadorSQLiteJSON`: SQLite → DAO SQLite → `AlmacenamientoJSONMasivo` → `datos/clientes.json` y `datos/pagos.json` ordenados.
- `ConexionUnica` mantiene una única conexión SQLite compartida; `Conexion` abre y cierra una por llamada (por eso tiene más coste, no menos: corrección en `CONTEXT2.md`).

## Flujo de una operación (ejemplo: devolución)

`Main` (opción 14, lee id de línea, empleado, cantidad y motivo) → `Servicios.registrarDevolucion` (abre conexión, `setAutoCommit(false)`) → `ReglasNegocio.validarDevolucionAcumulada` (`SELECT ... FOR UPDATE` sobre `linea_venta`, suma devoluciones, comprueba límite del empleado y calcula el importe con el precio cobrado) → `GasolineraDAO.insertarDevolucion` (PreparedStatement; además `trg_devolucion_no_excede_linea` vuelve a comprobarlo en MySQL) → `commit` → mensaje al usuario; si falla, `rollback` y `RECHAZADO: ...`.

## Cómo leer esta documentación

- `AGENTS.md`: reglas y decisiones. `CONTEXT.md`: estructura y capas. `CONTEXT2.md`: correcciones detectadas, mejoras de la Fase 1 y pendientes. `style.md`: forma de trabajar y de escribir código. `MEMORIA.md`: historias de usuario, 5 casos de uso y comprobación de los requisitos JDBC.
- `src/model/CONTEXT2.md.txt` no está vigente (borrador histórico); los modelos siguen planos en `src/model/`.
