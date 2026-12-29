# Gasolinera — Fase 2 (MySQL + JDBC)

Proyecto de **Acceso a Datos (2º DAM, RA2)**. Parte del proyecto Java de la Fase 1 y añade una aplicación de terminal sobre **MySQL** que cubre los escenarios de negocio sin ejecutar SQL a mano.

- Reglas y decisiones: `AGENTS.md`
- Estructura: `CONTEXT.md`
- Correcciones y mejoras de la Fase 1: `CONTEXT2.md`
- Estilo de trabajo: `style.md`
- **Memoria (≈70 historias de usuario, 5 casos de uso y requisitos JDBC): `MEMORIA.md`**

## Requisitos

- JDK 21 o superior.
- MySQL 8.0.16 o superior (los `CHECK` se aplican a partir de esa versión).
- Los `.jar` ya están incluidos en `fase2/lib/`: `mysql-connector-j-26.7.0.jar`, `junit-4.13.2.jar` y `hamcrest-core-1.3.jar`.

## 1. Configurar la conexión (sin credenciales en Git)

Copia `fase2/config/config.properties.example` a `fase2/config/config.properties` y rellena `db.user` y `db.password`. Ese fichero está ignorado por `.gitignore`.

También puedes usar variables de entorno en lugar del fichero: `DB_URL`, `DB_USER`, `DB_PASSWORD`.

## 2. Preparar la base de datos de pruebas

Doble clic en `fase2/preparar_bd.bat` (o desde la raíz):

```
javac -encoding UTF-8 -cp "fase2\lib\*" -d "fase2\out" fase2\src\gasolinera\*.java fase2\src\gasolinera\modelo\*.java
java -cp "fase2\lib\*;fase2\out" gasolinera.PrepararBD
```

Crea `gasolinera_test`, ejecuta `01_esquema.sql`, `02_triggers.sql`, `03_procedimiento.sql` y `04_datos.sql`. **Volver a ejecutarlo deja la BD en su estado inicial.**

## 3. Arrancar el menú y las pruebas

- `fase2/ejecutar_app.bat` → menú (`gasolinera.Main`), opciones 1–24.
- `fase2/interfaz_swing.bat` → **extras: interfaz gráfica Swing** (`gasolinera.VentanaGasolinera`), 4 pestañas que reutilizan `Servicios` sin duplicar lógica.
- `fase2/pruebas.bat` → **extra: batería JUnit 4** (`gasolinera.PruebasIntegracion`), 17 pruebas, reinicia la BD antes de cada una.

## 4. Comprobar los CSV y JSON de la Fase 1 (conservados)

Los ficheros de ejemplo `clientes.csv` y `pagos_repostajes.csv` están en la raíz y `Traductora` los lee de ahí:

```
rem 1) Borrar datos\clientes.json y datos\pagos.json para forzar la migración
rem 2) Arrancar la aplicación antigua (Fase 1, SQLite + JSON):
javac -encoding UTF-8 -cp "sqlite-jdbc-3.45.1.0.jar;slf4j-api-2.0.13.jar" -d out_fase1 src\*.java src\model\*.java
java -cp "out_fase1;sqlite-jdbc-3.45.1.0.jar;slf4j-api-2.0.13.jar" Main
rem    Elegir 1 en "¿Hay ficheros CSV que migrar?" -> se generan datos\*.json

rem 3) Exportar desde SQLite (tras lanzar sql\EjecutarScripts.java sobre gasolinera.db):
java -cp "out_fase1;sqlite-jdbc-3.45.1.0.jar;slf4j-api-2.0.13.jar" ExportadorSQLiteJSON
```

Detalle completo de esta comprobación y de todas las historias en `MEMORIA.md`.
