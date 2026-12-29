package gasolinera;

import gasolinera.modelo.HistorialPrecio;
import gasolinera.modelo.Producto;
import gasolinera.modelo.Venta;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Scanner;

/**
 * Menú de terminal de la Fase 2 (MySQL + JDBC).
 * Solo recoge datos del usuario, llama a Servicios y muestra resultados.
 * Toda la lógica de negocio está en ReglasNegocio/Servicios y todo el SQL en GasolineraDAO.
 */
public final class Main {

    private static final Scanner SC = new Scanner(System.in);

    private Main() {
    }

    public static void main(String[] args) {
        System.out.println("=== GASOLINERA FASE 2 (MySQL + JDBC) ===");
        try (Connection prueba = ConexionMySQL.abrir()) {
            System.out.println("Conectado a MySQL: " + prueba.getCatalog());
        } catch (SQLException e) {
            System.err.println("No se pudo conectar: " + e.getMessage());
            System.err.println("Acuérdate de ejecutar primero gasolinera.PrepararBD");
            return;
        }

        int opcion;
        do {
            imprimirMenu();
            opcion = leerInt("Elige una opción: ");
            try {
                ejecutar(opcion);
            } catch (ReglaException e) {
                System.out.println("RECHAZADO: " + e.getMessage());
            } catch (SQLException e) {
                System.out.println("ERROR DE BASE DE DATOS: " + e.getMessage());
            } catch (Exception e) {
                System.out.println("ERROR: " + e.getMessage());
            }
        } while (opcion != 0);

        System.out.println("Hasta luego.");
        SC.close();
    }

    private static void imprimirMenu() {
        System.out.println("\n--- 1. CATÁLOGO Y PRECIOS ---");
        System.out.println(" 1. Listar productos");
        System.out.println(" 2. Alta conjunta: producto + acuerdo de suministro (transacción)");
        System.out.println(" 3. Cambiar precio (dispara trg_historial_precio)");
        System.out.println(" 4. Ver historial de precios de un producto");
        System.out.println(" 5. Cambiar precio y deshacer (ROLLBACK del trigger)");
        System.out.println("--- 2. ESTACIONES, SURTIDORES Y PERSONAL ---");
        System.out.println(" 6. Alta conjunta: estación + configuración de facturación");
        System.out.println(" 7. Dar de baja surtidor (rechaza el último)");
        System.out.println(" 8. Asignar supervisor (evita ciclos)");
        System.out.println(" 9. Asignar función a empleado (evita solapamiento)");
        System.out.println("--- 3. PROVEEDORES, ACUERDOS Y CAMPAÑAS ---");
        System.out.println("10. Dar de baja acuerdo (rechaza el último)");
        System.out.println("11. Crear campaña (evita solapamiento de periodos)");
        System.out.println("--- 4. VENTAS, PAGOS Y DEVOLUCIONES ---");
        System.out.println("12. Crear ticket y añadir línea");
        System.out.println("13. Registrar pago (controla la suma de pagos)");
        System.out.println("14. Registrar devolución (controla devoluciones acumuladas)");
        System.out.println("15. Ver ticket (mapeo objeto-relacional + procedimiento almacenado)");
        System.out.println("16. Simular dos devoluciones simultáneas (concurrencia)");
        System.out.println("--- 5. LISTADOS Y DEMOSTRACIONES ---");
        System.out.println("17. Listar estaciones / surtidores / empleados / acuerdos / campañas / ventas");
        System.out.println("18. Demo transacción: COMMIT y ROLLBACK");
        System.out.println("--- 6. ENTIDADES MAESTRAS E INCIDENCIAS ---");
        System.out.println("19. Alta conjunta: cliente + tarjeta de fidelización");
        System.out.println("20. Alta de proveedor");
        System.out.println("21. Alta de surtidor");
        System.out.println("22. Abrir incidencia / cambiar estado");
        System.out.println("23. Anular venta abierta sin pagos ni devoluciones");
        System.out.println("24. Inscribir cliente en campaña");
        System.out.println(" 0. Salir");
    }

    private static void ejecutar(int opcion) throws Exception {
        switch (opcion) {
            case 1 -> {
                for (Producto p : Servicios.listarProductos()) {
                    System.out.println("  " + p);
                }
            }
            case 2 -> {
                String ref = leerTexto("Referencia nueva: ");
                String desc = leerTexto("Descripción: ");
                BigDecimal precioVenta = leerDecimal("Precio de venta: ");
                String modalidad = leerTexto("Modalidad (ENVASADO/GRANEL): ").toUpperCase();
                String envase = "ENVASADO".equals(modalidad) ? leerTexto("Formato envase: ") : null;
                BigDecimal precision = "GRANEL".equals(modalidad) ? leerDecimal("Precisión de pesada: ") : null;
                listar(GasolineraDAO.SQL_LISTAR_PROVEEDORES);
                int idProveedor = leerInt("id_proveedor: ");
                BigDecimal precioCompra = leerDecimal("Precio de compra: ");
                int plazo = leerInt("Plazo de entrega (días): ");
                System.out.println(Servicios.altaProductoConAcuerdo(ref, desc, precioVenta, modalidad,
                        envase, precision, idProveedor, precioCompra, plazo));
            }
            case 3 -> {
                int id = leerInt("id_producto: ");
                BigDecimal precio = leerDecimal("Nuevo precio de venta: ");
                HistorialPrecio h = Servicios.cambiarPrecio(id, precio);
                System.out.println("Precio actualizado. Registro creado por el trigger: "
                        + (h == null ? "(sin cambio)" : h));
            }
            case 4 -> {
                int id = leerInt("id_producto: ");
                try (Connection c = ConexionMySQL.abrir()) {
                    List<HistorialPrecio> hist = GasolineraDAO.listarHistorial(c, id);
                    if (hist.isEmpty()) {
                        System.out.println("Sin cambios de precio registrados.");
                    }
                    for (HistorialPrecio h : hist) {
                        System.out.println("  " + h);
                    }
                }
            }
            case 5 -> {
                int id = leerInt("id_producto: ");
                BigDecimal precio = leerDecimal("Precio que se cambiará y se deshará: ");
                System.out.println(Servicios.cambiarPrecioConRollbackDemo(id, precio));
            }
            case 6 -> {
                String codEst = leerTexto("Código de estación: ");
                String nombre = leerTexto("Nombre comercial: ");
                String codConf = leerTexto("Código de configuración: ");
                String serie = leerTexto("Serie de ticket: ");
                System.out.println(Servicios.altaEstacionConConfiguracion(codEst, nombre, codConf, serie));
            }
            case 7 -> {
                listar(GasolineraDAO.SQL_LISTAR_SURTIDORES);
                System.out.println(Servicios.bajaSurtidor(leerInt("id_surtidor a borrar: ")));
            }
            case 8 -> {
                listar(GasolineraDAO.SQL_LISTAR_EMPLEADOS);
                int idEmpleado = leerInt("id_empleado: ");
                String resp = leerTexto("id_supervisor (vacío para ninguno): ");
                Integer idSupervisor = resp.isBlank() ? null : Integer.parseInt(resp);
                System.out.println(Servicios.asignarSupervisor(idEmpleado, idSupervisor));
            }
            case 9 -> {
                listar(GasolineraDAO.SQL_LISTAR_EMPLEADOS);
                int idEmpleado = leerInt("id_empleado: ");
                String tipo = leerTexto("Función (CAJERO/EXPENDEDOR/RESPONSABLE_TIENDA/JEFE_ESTACION): ").toUpperCase();
                LocalDate inicio = leerFecha("Fecha inicio (AAAA-MM-DD): ");
                String finTxt = leerTexto("Fecha fin (AAAA-MM-DD o vacío): ");
                LocalDate fin = finTxt.isBlank() ? null : LocalDate.parse(finTxt);
                String limTxt = leerTexto("Límite de devolución (o vacío): ");
                BigDecimal limite = limTxt.isBlank() ? null : new BigDecimal(limTxt);
                System.out.println(Servicios.asignarFuncion(idEmpleado, tipo, inicio, fin, limite));
            }
            case 10 -> {
                listar(GasolineraDAO.SQL_LISTAR_ACUERDOS);
                System.out.println(Servicios.bajaAcuerdo(leerInt("id_acuerdo a borrar: ")));
            }
            case 11 -> {
                String codigo = leerTexto("Código de campaña: ");
                String nombre = leerTexto("Nombre: ");
                LocalDate inicio = leerFecha("Fecha inicio (AAAA-MM-DD): ");
                LocalDate fin = leerFecha("Fecha fin (AAAA-MM-DD): ");
                System.out.println(Servicios.crearCampana(codigo, nombre, inicio, fin));
            }
            case 12 -> {
                String referencia = leerTexto("Referencia del ticket: ");
                int idEstacion = leerInt("id_estacion: ");
                int idEmpleado = leerInt("id_empleado: ");
                String cli = leerTexto("id_cliente (vacío si no hay): ");
                Integer idCliente = cli.isBlank() ? null : Integer.parseInt(cli);
                int idVenta = Servicios.crearVenta(referencia, idEstacion, idEmpleado, idCliente);
                System.out.println("Ticket creado con id " + idVenta);
                for (Producto p : Servicios.listarProductos()) {
                    System.out.println("  " + p);
                }
                int idProducto = leerInt("id_producto de la línea: ");
                BigDecimal cantidad = leerDecimal("Cantidad: ");
                int idLinea = Servicios.anadirLineaVenta(idVenta, idProducto, cantidad);
                System.out.println("Línea " + idLinea + " añadida al ticket " + idVenta);
            }
            case 13 -> {
                listar(GasolineraDAO.SQL_LISTAR_VENTAS);
                int idVenta = leerInt("id_venta: ");
                System.out.println(Servicios.resumenTicketProcedimiento(idVenta));
                BigDecimal importe = leerDecimal("Importe del pago: ");
                String medio = leerTexto("Medio (EFECTIVO/TARJETA/BIZUM/VALE): ").toUpperCase();
                String ref = leerTexto("Referencia de operación (o vacío): ");
                System.out.println(Servicios.registrarPago(idVenta, importe, medio, ref.isBlank() ? null : ref));
            }
            case 14 -> {
                int idLinea = leerInt("id_linea_venta: ");
                listar(GasolineraDAO.SQL_LISTAR_EMPLEADOS);
                int idEmpleado = leerInt("id_empleado que gestiona la devolución: ");
                BigDecimal cantidad = leerDecimal("Cantidad a devolver: ");
                String motivo = leerTexto("Motivo: ");
                System.out.println(Servicios.registrarDevolucion(idLinea, idEmpleado, cantidad, motivo, false));
            }
            case 15 -> {
                int idVenta = leerInt("id_venta: ");
                Venta v = Servicios.verTicket(idVenta);
                System.out.println(v);
                System.out.println("Resumen por procedimiento almacenado: "
                        + Servicios.resumenTicketProcedimiento(idVenta));
            }
            case 16 -> System.out.println(Servicios.demoDevolucionesSimultaneas());
            case 17 -> {
                System.out.println("\n-- Estaciones --");
                listar(GasolineraDAO.SQL_LISTAR_ESTACIONES);
                System.out.println("-- Surtidores --");
                listar(GasolineraDAO.SQL_LISTAR_SURTIDORES);
                System.out.println("-- Empleados --");
                listar(GasolineraDAO.SQL_LISTAR_EMPLEADOS);
                System.out.println("-- Clientes --");
                listar(GasolineraDAO.SQL_LISTAR_CLIENTES);
                System.out.println("-- Proveedores --");
                listar(GasolineraDAO.SQL_LISTAR_PROVEEDORES);
                System.out.println("-- Acuerdos --");
                listar(GasolineraDAO.SQL_LISTAR_ACUERDOS);
                System.out.println("-- Funciones --");
                listar(GasolineraDAO.SQL_LISTAR_FUNCIONES);
                System.out.println("-- Campañas --");
                listar(GasolineraDAO.SQL_LISTAR_CAMPANAS);
                System.out.println("-- Ventas --");
                listar(GasolineraDAO.SQL_LISTAR_VENTAS);
                System.out.println("-- Incidencias --");
                listar(GasolineraDAO.SQL_LISTAR_INCIDENCIAS);
            }
            case 18 -> System.out.println(Servicios.demoTransaccionCommitYRollback());
            case 19 -> {
                String codigo = leerTexto("Código de cliente: ");
                String nombre = leerTexto("Nombre: ");
                String telefono = leerTexto("Teléfono: ");
                String email = leerTexto("Email: ");
                String tarjeta = leerTexto("Número de tarjeta de fidelización: ");
                System.out.println(Servicios.altaClienteConTarjeta(codigo, nombre, telefono, email, tarjeta));
            }
            case 20 -> {
                String codigo = leerTexto("Código interno: ");
                String nif = leerTexto("NIF: ");
                String razon = leerTexto("Razón social: ");
                String telefono = leerTexto("Teléfono: ");
                String email = leerTexto("Email: ");
                System.out.println(Servicios.altaProveedor(codigo, nif, razon, telefono, email));
            }
            case 21 -> {
                String codigo = leerTexto("Código de equipo: ");
                int numero = leerInt("Número visible: ");
                String tipo = leerTexto("Tipo de combustible: ");
                String estado = leerTexto("Estado (OPERATIVO/AVERIADO/MANTENIMIENTO): ").toUpperCase();
                listar(GasolineraDAO.SQL_LISTAR_ESTACIONES);
                int idEstacion = leerInt("id_estacion: ");
                System.out.println(Servicios.altaSurtidor(codigo, numero, tipo, estado, idEstacion));
            }
            case 22 -> {
                System.out.println("1. Abrir incidencia   2. Cambiar estado");
                int sub = leerInt("Elige: ");
                if (sub == 1) {
                    String referencia = leerTexto("Referencia: ");
                    String descripcion = leerTexto("Descripción: ");
                    int idEstacion = leerInt("id_estacion: ");
                    String emp = leerTexto("id_empleado responsable (o vacío): ");
                    Integer idEmpleado = emp.isBlank() ? null : Integer.parseInt(emp);
                    System.out.println(Servicios.abrirIncidencia(referencia, descripcion, idEstacion, idEmpleado));
                } else {
                    listar(GasolineraDAO.SQL_LISTAR_INCIDENCIAS);
                    int idIncidencia = leerInt("id_incidencia: ");
                    String estado = leerTexto("Nuevo estado (ABIERTA/EN_CURSO/RESUELTA/CERRADA): ").toUpperCase();
                    System.out.println(Servicios.cambiarEstadoIncidencia(idIncidencia, estado));
                }
            }
            case 23 -> {
                listar(GasolineraDAO.SQL_LISTAR_VENTAS);
                System.out.println(Servicios.anularVenta(leerInt("id_venta a anular: ")));
            }
            case 24 -> {
                listar(GasolineraDAO.SQL_LISTAR_CLIENTES);
                int idCliente = leerInt("id_cliente: ");
                listar(GasolineraDAO.SQL_LISTAR_CAMPANAS);
                int idCampana = leerInt("id_campana: ");
                LocalDate fecha = leerFecha("Fecha de inscripción (AAAA-MM-DD): ");
                System.out.println(Servicios.inscribirEnCampana(idCliente, idCampana, fecha));
            }
            case 0 -> { /* salir */ }
            default -> System.out.println("Opción no válida.");
        }
    }

    private static void listar(String sql) throws SQLException {
        try (Connection c = ConexionMySQL.abrir()) {
            for (String fila : GasolineraDAO.listarTexto(c, sql)) {
                System.out.println("  " + fila);
            }
        }
    }

    private static String leerTexto(String mensaje) {
        System.out.print(mensaje);
        return SC.nextLine().trim();
    }

    private static int leerInt(String mensaje) {
        return Integer.parseInt(leerTexto(mensaje));
    }

    private static BigDecimal leerDecimal(String mensaje) {
        return new BigDecimal(leerTexto(mensaje));
    }

    private static LocalDate leerFecha(String mensaje) {
        return LocalDate.parse(leerTexto(mensaje));
    }
}
