package gasolinera;

import gasolinera.modelo.HistorialPrecio;
import gasolinera.modelo.Producto;
import gasolinera.modelo.Venta;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Capa de lógica de negocio: coordina DAO + ReglasNegocio + transacciones.
 * El menú solo recoge datos y muestra resultados; aquí se decide todo.
 */
public final class Servicios {

    private Servicios() {
    }

    @FunctionalInterface
    private interface AccionBD<T> {
        T ejecutar(Connection c) throws Exception;
    }

    /** Abre conexión, desactiva autocommit, hace commit o rollback y siempre cierra. */
    private static <T> T transaccion(AccionBD<T> accion) throws SQLException {
        try (Connection c = ConexionMySQL.abrir()) {
            boolean anterior = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                T resultado = accion.ejecutar(c);
                c.commit();
                return resultado;
            } catch (Exception e) {
                c.rollback();
                if (e instanceof SQLException se) {
                    throw se;
                }
                if (e instanceof RuntimeException re) {
                    throw re;
                }
                throw new SQLException(e);
            } finally {
                c.setAutoCommit(anterior);
            }
        }
    }

    // -------------------- ALTAS CONJUNTAS (varios pasos, una transacción) --------------------

    /** Crea configuración de facturación + estación a la vez. Si falla la estación, se borra la configuración. */
    public static String altaEstacionConConfiguracion(String codigoEstacion, String nombre,
                                                      String codigoConfig, String serieTicket) throws SQLException {
        return transaccion(c -> {
            if (codigoEstacion.isBlank() || nombre.isBlank() || codigoConfig.isBlank()) {
                throw new ReglaException("Código de estación, nombre y código de configuración son obligatorios");
            }
            int idConfig = GasolineraDAO.insertarConfiguracion(c, codigoConfig, serieTicket,
                    "Gracias por su visita - Vuelva pronto");
            int idEstacion = GasolineraDAO.insertarEstacion(c, codigoEstacion, nombre,
                    "Dirección pendiente", "900000000", "estacion@gasolinerasdam.com",
                    LocalDate.now(), "06:00:00", "22:00:00", false, idConfig);
            return "Alta conjunta OK: configuración " + idConfig + " + estación " + idEstacion;
        });
    }

    /** Crea producto + acuerdo de suministro a la vez (transacción). */
    public static String altaProductoConAcuerdo(String referencia, String descripcion,
                                                BigDecimal precioVenta, String modalidad,
                                                String formatoEnvase, BigDecimal precisionPesada,
                                                int idProveedor, BigDecimal precioCompra,
                                                int plazoEntregaDias) throws SQLException {
        return transaccion(c -> {
            ReglasNegocio.validarPositivo(precioVenta, "El precio de venta");
            ReglasNegocio.validarPositivo(precioCompra, "El precio de compra");
            if ("GRANEL".equals(modalidad) && (precisionPesada == null || formatoEnvase != null)) {
                throw new ReglaException("Un producto GRANEL necesita precisión de pesada y sin envase");
            }
            if ("ENVASADO".equals(modalidad) && (formatoEnvase == null || precisionPesada != null)) {
                throw new ReglaException("Un producto ENVASADO necesita formato de envase y sin precisión");
            }
            int idProducto = GasolineraDAO.insertarProducto(c, referencia, descripcion,
                    precioVenta, modalidad, formatoEnvase, precisionPesada);
            int idAcuerdo = GasolineraDAO.insertarAcuerdo(c, idProveedor, idProducto,
                    "REF-" + referencia, precioCompra, plazoEntregaDias);
            return "Alta conjunta OK: producto " + idProducto + " + acuerdo " + idAcuerdo;
        });
    }

    // -------------------- PRECIOS Y TRIGGER --------------------

    /** Cambia el precio y devuelve el registro que creó automáticamente trg_historial_precio. */
    public static HistorialPrecio cambiarPrecio(int idProducto, BigDecimal precioNuevo) throws SQLException {
        return transaccion(c -> {
            ReglasNegocio.validarPositivo(precioNuevo, "El precio");
            int filas = GasolineraDAO.cambiarPrecio(c, idProducto, precioNuevo);
            if (filas == 0) {
                throw new ReglaException("No existe el producto " + idProducto);
            }
            List<HistorialPrecio> historial = GasolineraDAO.listarHistorial(c, idProducto);
            return historial.isEmpty() ? null : historial.get(historial.size() - 1);
        });
    }

    /** Cambia el precio y provoca un ROLLBACK a propósito: precio e historial se revierten. */
    public static String cambiarPrecioConRollbackDemo(int idProducto, BigDecimal precioNuevo)
            throws SQLException {
        try {
            transaccion(c -> {
                GasolineraDAO.cambiarPrecio(c, idProducto, precioNuevo);
                throw new ReglaException("Fallo forzado después del UPDATE para demostrar ROLLBACK");
            });
        } catch (ReglaException esperado) {
            // Era esperado: la transacción ya hizo rollback
        }
        BigDecimal precioFinal;
        try (Connection c = ConexionMySQL.abrir()) {
            precioFinal = GasolineraDAO.buscarProducto(c, idProducto).getPrecioVenta();
        }
        return "Cambio a " + precioNuevo + " € deshecho con ROLLBACK. Precio actual: " + precioFinal + " €";
    }

    // -------------------- BAJAS Y CONTROL DE CICLOS / PERIODOS --------------------

    public static String bajaSurtidor(int idSurtidor) throws SQLException {
        return transaccion(c -> {
            ReglasNegocio.validarBajaUltimoSurtidor(c, idSurtidor);
            GasolineraDAO.eliminarSurtidor(c, idSurtidor);
            return "Surtidor " + idSurtidor + " dado de baja";
        });
    }

    public static String bajaAcuerdo(int idAcuerdo) throws SQLException {
        return transaccion(c -> {
            ReglasNegocio.validarBajaUltimoAcuerdo(c, idAcuerdo);
            GasolineraDAO.eliminarAcuerdo(c, idAcuerdo);
            return "Acuerdo " + idAcuerdo + " dado de baja";
        });
    }

    public static String asignarSupervisor(int idEmpleado, Integer idSupervisor) throws SQLException {
        return transaccion(c -> {
            ReglasNegocio.validarCicloSupervision(c, idEmpleado, idSupervisor);
            if (GasolineraDAO.actualizarSupervisor(c, idEmpleado, idSupervisor) == 0) {
                throw new ReglaException("No existe el empleado " + idEmpleado);
            }
            return "Supervisor actualizado para el empleado " + idEmpleado;
        });
    }

    public static String asignarFuncion(int idEmpleado, String tipoFuncion,
                                        LocalDate inicio, LocalDate fin,
                                        BigDecimal limiteDevolucion) throws SQLException {
        return transaccion(c -> {
            ReglasNegocio.validarSolapamientoFuncion(c, idEmpleado, inicio, fin);
            int id = GasolineraDAO.insertarAsignacionFuncion(c, idEmpleado, tipoFuncion,
                    inicio, fin, limiteDevolucion);
            return "Función " + tipoFuncion + " registrada con id " + id;
        });
    }

    public static String crearCampana(String codigo, String nombre, LocalDate inicio, LocalDate fin)
            throws SQLException {
        return transaccion(c -> {
            ReglasNegocio.validarSolapamientoCampana(c, inicio, fin);
            int id = GasolineraDAO.insertarCampana(c, codigo, nombre, inicio, fin);
            return "Campaña '" + nombre + "' registrada con id " + id;
        });
    }

    // -------------------- VENTAS, PAGOS Y DEVOLUCIONES --------------------

    public static int crearVenta(String referenciaTicket, int idEstacion, int idEmpleado,
                                 Integer idCliente) throws SQLException {
        return transaccion(c -> {
            if (referenciaTicket.isBlank()) {
                throw new ReglaException("La referencia del ticket es obligatoria");
            }
            return GasolineraDAO.crearVenta(c, referenciaTicket, idEstacion, idEmpleado, idCliente);
        });
    }

    /** El precio se toma del catálogo en el momento de la venta y queda fijado en la línea. */
    public static int anadirLineaVenta(int idVenta, int idProducto, BigDecimal cantidad) throws SQLException {
        return transaccion(c -> {
            ReglasNegocio.validarPositivo(cantidad, "La cantidad");
            ReglasNegocio.validarProductoActivo(c, idProducto);
            Producto p = GasolineraDAO.buscarProducto(c, idProducto);
            if (p == null) {
                throw new ReglaException("No existe el producto " + idProducto);
            }
            Venta venta = GasolineraDAO.buscarVentaConDetalle(c, idVenta);
            if (venta == null) {
                throw new ReglaException("No existe la venta " + idVenta);
            }
            BigDecimal importe = cantidad.multiply(p.getPrecioVenta()).setScale(2, RoundingMode.HALF_UP);
            int orden = venta.getLineas().size() + 1;
            return GasolineraDAO.insertarLinea(c, idVenta, orden, idProducto,
                    cantidad, p.getPrecioVenta(), importe);
        });
    }

    public static String registrarPago(int idVenta, BigDecimal importe, String medioPago,
                                       String referenciaOperacion) throws SQLException {
        return transaccion(c -> {
            ReglasNegocio.validarSumaPagos(c, idVenta, importe, true); // FOR UPDATE sobre venta
            int idPago = GasolineraDAO.insertarPago(c, idVenta, importe, medioPago, referenciaOperacion);
            BigDecimal total = GasolineraDAO.buscarVentaConDetalle(c, idVenta).totalLineas();
            BigDecimal pagado = GasolineraDAO.buscarVentaConDetalle(c, idVenta).totalPagado();
            if (pagado.compareTo(total) == 0) {
                GasolineraDAO.actualizarEstadoVenta(c, idVenta, "PAGADA");
            }
            return "Pago " + idPago + " registrado (" + importe + " €). Pagado total: " + pagado
                    + " € de " + total + " €";
        });
    }

    /** Bloquea la línea con FOR UPDATE y valida devoluciones acumuladas antes de insertar. */
    public static String registrarDevolucion(int idLineaVenta, int idEmpleado,
                                             BigDecimal cantidad, String motivo,
                                             boolean aptaReventa) throws SQLException {
        return transaccion(c -> {
            BigDecimal importe = ReglasNegocio.validarDevolucionAcumulada(
                    c, idLineaVenta, idEmpleado, cantidad, true);
            int id = GasolineraDAO.insertarDevolucion(c, idLineaVenta, idEmpleado,
                    cantidad, importe, motivo, aptaReventa);
            return "Devolución " + id + " registrada: " + cantidad + " unidades por " + importe + " €";
        });
    }

    /** Reconstruye el ticket completo con líneas y pagos (mapeo objeto-relacional). */
    public static Venta verTicket(int idVenta) throws SQLException {
        try (Connection c = ConexionMySQL.abrir()) {
            Venta v = GasolineraDAO.buscarVentaConDetalle(c, idVenta);
            if (v == null) {
                throw new ReglaException("No existe la venta " + idVenta);
            }
            return v;
        }
    }

    /** Llama al procedimiento almacenado sp_resumen_ticket con CallableStatement. */
    public static String resumenTicketProcedimiento(int idVenta) throws SQLException {
        try (Connection c = ConexionMySQL.abrir();
             CallableStatement cs = c.prepareCall("{CALL sp_resumen_ticket(?, ?, ?, ?, ?)}")) {
            cs.setInt(1, idVenta);
            cs.registerOutParameter(2, Types.DECIMAL);
            cs.registerOutParameter(3, Types.DECIMAL);
            cs.registerOutParameter(4, Types.DECIMAL);
            cs.registerOutParameter(5, Types.VARCHAR);
            cs.execute();
            return "Ticket " + idVenta + " | total líneas: " + cs.getBigDecimal(2)
                    + " € | ya pagado: " + cs.getBigDecimal(3)
                    + " € | pendiente: " + cs.getBigDecimal(4)
                    + " € | estado: " + cs.getString(5);
        }
    }

    // -------------------- ENTIDADES MAESTRAS E INCIDENCIAS --------------------

    /** Alta conjunta de cliente y tarjeta de fidelización asignada. */
    public static String altaClienteConTarjeta(String codigo, String nombre, String telefono,
                                               String email, String numeroTarjeta) throws SQLException {
        return transaccion(c -> {
            if (codigo.isBlank() || nombre.isBlank() || numeroTarjeta.isBlank()) {
                throw new ReglaException("Código, nombre y número de tarjeta son obligatorios");
            }
            int idCliente = GasolineraDAO.insertarCliente(c, codigo, nombre, telefono, email);
            int idTarjeta = GasolineraDAO.insertarTarjeta(c, numeroTarjeta,
                    LocalDate.now(), LocalDate.now(), idCliente);
            return "Alta conjunta OK: cliente " + idCliente + " + tarjeta " + idTarjeta;
        });
    }

    public static String altaProveedor(String codigo, String nif, String razonSocial,
                                       String telefono, String email) throws SQLException {
        return transaccion(c -> {
            if (codigo.isBlank() || nif.isBlank() || razonSocial.isBlank()) {
                throw new ReglaException("Código, NIF y razón social son obligatorios");
            }
            return "Proveedor " + GasolineraDAO.insertarProveedor(c, codigo, nif, razonSocial, telefono, email)
                    + " registrado";
        });
    }

    public static String altaSurtidor(String codigoEquipo, int numeroVisible, String tipoCombustible,
                                      String estado, int idEstacion) throws SQLException {
        return transaccion(c -> {
            ReglasNegocio.validarPositivo(new BigDecimal(numeroVisible), "El número visible");
            if (!List.of("OPERATIVO", "AVERIADO", "MANTENIMIENTO").contains(estado)) {
                throw new ReglaException("Estado no válido: OPERATIVO, AVERIADO o MANTENIMIENTO");
            }
            return "Surtidor " + GasolineraDAO.insertarSurtidor(c, codigoEquipo, numeroVisible,
                    tipoCombustible, estado, idEstacion) + " registrado";
        });
    }

    public static String abrirIncidencia(String referencia, String descripcion, int idEstacion,
                                         Integer idEmpleado) throws SQLException {
        return transaccion(c -> {
            if (referencia.isBlank() || descripcion.isBlank()) {
                throw new ReglaException("Referencia y descripción son obligatorias");
            }
            return "Incidencia " + GasolineraDAO.insertarIncidencia(c, referencia, descripcion,
                    idEstacion, idEmpleado) + " abierta";
        });
    }

    public static String cambiarEstadoIncidencia(int idIncidencia, String estado) throws SQLException {
        return transaccion(c -> {
            if (!List.of("ABIERTA", "EN_CURSO", "RESUELTA", "CERRADA").contains(estado)) {
                throw new ReglaException("Estado no válido: ABIERTA, EN_CURSO, RESUELTA o CERRADA");
            }
            if (GasolineraDAO.actualizarEstadoIncidencia(c, idIncidencia, estado) == 0) {
                throw new ReglaException("No existe la incidencia " + idIncidencia);
            }
            return "Incidencia " + idIncidencia + " -> " + estado;
        });
    }

    /** Solo se anula una venta ABIERTA sin pagos ni devoluciones registradas. */
    public static String anularVenta(int idVenta) throws SQLException {
        return transaccion(c -> {
            int pagos = GasolineraDAO.contarEntero(c,
                    "SELECT COUNT(*) FROM pago WHERE id_venta = ?", idVenta);
            int devoluciones = GasolineraDAO.contarEntero(c,
                    "SELECT COUNT(*) FROM devolucion d JOIN linea_venta l ON d.id_linea_venta = l.id "
                            + "WHERE l.id_venta = ?", idVenta);
            if (pagos > 0 || devoluciones > 0) {
                throw new ReglaException("No se puede anular: la venta ya tiene pagos o devoluciones");
            }
            if (GasolineraDAO.anularVenta(c, idVenta) == 0) {
                throw new ReglaException("No existe la venta " + idVenta + " o ya está PAGADA/ANULADA");
            }
            return "Venta " + idVenta + " anulada";
        });
    }

    public static String inscribirEnCampana(int idCliente, int idCampana, LocalDate fechaInscripcion)
            throws SQLException {
        return transaccion(c -> {
            ReglasNegocio.validarInscripcionCampana(c, idCampana, fechaInscripcion);
            return "Inscripción " + GasolineraDAO.insertarInscripcionCampana(c, idCliente, idCampana,
                    fechaInscripcion) + " registrada";
        });
    }

    // -------------------- DEMOSTRACIONES DEL PDF --------------------

    /** Req. 5: una operación válida se confirma con commit; repetida con un fallo se revierte. */
    public static String demoTransaccionCommitYRollback() throws SQLException {
        StringBuilder informe = new StringBuilder();
        String refOk = "DEMO-OK-" + System.currentTimeMillis();
        String mensajeOk = altaProductoConAcuerdo(refOk, "Producto demo commit",
                new BigDecimal("10.000"), "ENVASADO", "Botella 1L", null,
                1, new BigDecimal("7.000"), 3);
        informe.append("1) Caso válido -> COMMIT: ").append(mensajeOk).append('\n');

        int antes = listarProductos().size();
        String refMal = "DEMO-ERR-" + System.currentTimeMillis();
        try {
            // precio_compra = -1 incumple CHECK chk_precio_compra tras insertar el producto
            altaProductoConAcuerdo(refMal, "Producto demo rollback",
                    new BigDecimal("12.000"), "ENVASADO", "Botella 2L", null,
                    1, new BigDecimal("-1.000"), 3);
            informe.append("2) ERROR: se esperaba que fallara\n");
        } catch (SQLException esperado) {
            int despues = listarProductos().size();
            informe.append("2) Paso 2 falla (CHECK chk_precio_compra) -> ROLLBACK. ")
                    .append("Productos antes: ").append(antes)
                    .append(", después: ").append(despues)
                    .append(". No quedó ningún producto a medias.\n");
        }
        return informe.toString();
    }

    public static List<Producto> listarProductos() throws SQLException {
        try (Connection c = ConexionMySQL.abrir()) {
            return GasolineraDAO.listarProductos(c);
        }
    }

    /**
     * Req. del PDF: dos ejecuciones simultáneas intentan devolver 6 + 6 unidades
     * de una línea con 10 pendientes. Cada una por separado sería válida, pero
     * juntas superan el límite. Solo debe registrarse la primera.
     */
    public static String demoDevolucionesSimultaneas() throws SQLException {
        int idVenta;
        int idLinea;
        String ticket = "SIM-" + System.currentTimeMillis();
        idVenta = crearVenta(ticket, 1, 2, 1);
        idLinea = anadirLineaVenta(idVenta, 3, new BigDecimal("10.000"));

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch salida = new CountDownLatch(1);
        try {
            List<Future<String>> resultados = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                resultados.add(pool.submit(() -> {
                    salida.await(); // ambas arrancan a la vez
                    try {
                        return registrarDevolucion(idLinea, 1, new BigDecimal("6.000"),
                                "Devolución simultánea de prueba", false);
                    } catch (ReglaException | SQLException e) {
                        return "RECHAZADA: " + e.getMessage();
                    }
                }));
            }
            salida.countDown();
            StringBuilder informe = new StringBuilder();
            informe.append("Ticket ").append(ticket).append(", línea ").append(idLinea)
                    .append(" (10.000 unidades), dos hilos piden 6.000 cada uno:\n");
            for (int i = 0; i < resultados.size(); i++) {
                informe.append("  Hilo ").append(i + 1).append(": ")
                        .append(resultados.get(i).get()).append('\n');
            }
            try (Connection c = ConexionMySQL.abrir()) {
                BigDecimal total = new BigDecimal(GasolineraDAO.listarTexto(c,
                        "SELECT COALESCE(SUM(cantidad_devuelta),0) FROM devolucion WHERE id_linea_venta = "
                                + idLinea).get(0));
                informe.append("  Total devuelto en MySQL: ").append(total).append(" (máximo 10.000)");
            }
            return informe.toString();
        } catch (Exception e) {
            throw new SQLException("Error en la simulación simultánea", e);
        } finally {
            pool.shutdown();
        }
    }
}
