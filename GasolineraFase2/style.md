# style.md — Cómo trabajo yo en este proyecto

Este fichero está en la raíz de `GasolineraFase2/`, junto a `AGENTS.md`, `CONTEXT.md`, `CONTEXT2.md`, `README.md` y `MEMORIA.md`. Resume mis decisiones y mi forma de trabajar.

## Dónde están mis archivos

- `AGENTS.md` → raíz: reglas, entorno, permisos y decisiones corregidas.
- `CONTEXT.md` → raíz: estructura real, capas y flujos.
- `CONTEXT2.md` → raíz: correcciones aplicadas, mejoras de la Fase 1 y pendientes.
- `style.md` → raíz: este resumen.
- `README.md` → raíz: guía rápida para arrancar.
- `MEMORIA.md` → raíz: catálogo de historias, casos de uso y requisitos JDBC.
- `src/model/CONTEXT2.md.txt` → borrado: era solo un borrador antiguo con propuestas de subpaquetes que no se aplicaron.

El código de la Fase 1 está en `src/` y `src/model/`, sus scripts en `sql/` y los JSON generados en `datos/`. El código nuevo de la Fase 2 está en `fase2/` (`src/gasolinera/`, `sql/`, `lib/`, `config/` y los `.bat`).

## Cómo organizo el proyecto

- Trabajo por capas separadas: **interfaz** (`Main`), **lógica de negocio** (`Servicios` + `ReglasNegocio`), **persistencia** (`GasolineraDAO`), **modelo** (`modelo/`) y **documentación** en la raíz.
- El menú no contiene SQL ni reglas de negocio; solo lee datos y muestra resultados.
- Una regla = un único método en `ReglasNegocio`. Si dos operaciones necesitan el mismo control, llaman al mismo método.
- Todo el SQL va en `GasolineraDAO`, con valores parametrizados (`PreparedStatement`), `try-with-resources` y la `Connection` recibida como parámetro.
- Las operaciones de varios pasos (altas conjuntas, pagos, devoluciones) se hacen dentro de una transacción en `Servicios`: `commit` si todo sale bien, `rollback` si falla cualquier paso.
- MySQL pone las restricciones (`PRIMARY KEY`, `UNIQUE`, `FOREIGN KEY`, `CHECK`) y los triggers (`trg_historial_precio`, `trg_pago_no_excede_venta`, `trg_devolucion_no_excede_linea`); Java pone los controles con mensajes claros y el bloqueo `SELECT ... FOR UPDATE`.
- Los CSV (`clientes.csv`, `pagos_repostajes.csv`) siguen en la raíz; `Traductora` los migra a `datos/*.json` al arrancar la Fase 1 si no hay JSON.

## Cómo escribo el código

- Nombres y comentarios en español, con los bloques `// ATRIBUTOS`, `// CONSTRUCTOR`, `// GETTERS Y SETTERS` y `// STRING` en los modelos.
- Dinero y cantidades con `BigDecimal`, nunca `double` (evita errores de redondeo).
- Métodos con nombres en español (`cambiarPrecio`, `registrarDevolucion`, `bajaUltimoSurtidor`...).
- Constantes de consulta (`SQL_LISTAR_*`) en el DAO para los listados del menú; nunca concateno texto escrito por el usuario en una consulta SQL.
- Conservo las clases originales aunque añada una versión corregida; no borro trabajo previo sin preguntar.
- Mantengo la documentación limpia y escribo los fallos y cambios que voy corrigiendo en `CONTEXT2.md`.

## Cómo trabajo contigo

- Si hay duda o contradicción entre la documentación y el código, quiero que me lo preguntes o me lo corrijas, y que quede escrito en `CONTEXT2.md`.
- Si digo «no hagas nada» o «deshaz lo hecho», revierte tus cambios y espera confirmación antes de continuar.
- Cuando pida documentación, suelo dictar yo el contenido: añade solo lo que falte para entender, sin reescribir lo que ya está bien.
- Prefiero cambios pequeños y verificables: dime qué has tocado y qué queda pendiente al final.
- Para explicar una operación en clase, sigo siempre la misma ruta: opción del menú → método de `Servicios` → regla de `ReglasNegocio` → método de `GasolineraDAO` → qué hace MySQL (restricción/trigger/transacción) → mensaje que ve el usuario.
