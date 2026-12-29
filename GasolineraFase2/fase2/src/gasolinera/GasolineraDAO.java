package gasolinera;

import gasolinera.modelo.HistorialPrecio;
import gasolinera.modelo.LineaVenta;
import gasolinera.modelo.Pago;
import gasolinera.modelo.Producto;
import gasolinera.modelo.Venta;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Capa de persistencia: TODO el SQL de la aplicación está aquí.
 * Usa PreparedStatement (valores parametrizados) y try-with-resources para
 * cerrar ResultSet, PreparedStatement y Statement incluso si hay error.
 * La Connection se recibe como parámetro: quien la abre y hace commit/rollback
 * es el servicio, así una operación de varios pasos comparte transacción.
 */
public final class GasolineraDAO {

    // Consultas de solo lectura para listados simples del menú (SQL constantes, nunca entradas del usuario)
    public static final String SQL_LISTAR_ESTACIONES =
            "SELECT e.id, e.codigo_interno, e.nombre_comercial, c.serie_ticket "
                    + "FROM estacion e JOIN configuracion_facturacion c ON e.id_configuracion = c.id ORDER BY e.id";
    public static final String SQL_LISTAR_SURTIDORES =
            "SELECT id, codigo_equipo, numero_visible, tipo_combustible, estado_servicio, id_estacion "
                    + "FROM surtidor ORDER BY id";
    public static final String SQL_LISTAR_EMPLEADOS =
            "SELECT id, numero_interno, nombre, id_estacion, id_supervisor FROM empleado ORDER BY id";
    public static final String SQL_LISTAR_CLIENTES =
            "SELECT id, codigo_cliente, nombre, telefono FROM cliente ORDER BY id";
    public static final String SQL_LISTAR_PROVEEDORES =
            "SELECT id, codigo_interno, nif, razon_social FROM proveedor ORDER BY id";
    public static final String SQL_LISTAR_ACUERDOS =
            "SELECT a.id, a.id_proveedor, a.id_producto, a.precio_compra, a.plazo_entrega_dias "
                    + "FROM acuerdo_suministro a ORDER BY a.id";
    public static final String SQL_LISTAR_CAMPANAS =
            "SELECT id, codigo_campana, nombre, fecha_inicio, fecha_fin FROM campana ORDER BY id";
    public static final String SQL_LISTAR_VENTAS =
            "SELECT id, referencia_ticket, fecha_hora, estado FROM venta ORDER BY id";
    public static final String SQL_LISTAR_INCIDENCIAS =
            "SELECT id, referencia, estado, id_estacion FROM incidencia ORDER BY id";
    public static final String SQL_LISTAR_FUNCIONES =
            "SELECT id, id_empleado, tipo_funcion, fecha_inicio, fecha_fin FROM asignacion_funcion ORDER BY id";

    private GasolineraDAO() {
    }

    // -------------------- CATÁLOGO Y PRECIOS --------------------

    public static List<Producto> listarProductos(Connection c) throws SQLException {
        List<Producto> lista = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT id, referencia_comercial, descripcion, precio_venta, estado, modalidad, "
                        + "formato_envase, precision_pesada FROM producto ORDER BY id");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                lista.add(new Producto(rs.getInt(1), rs.getString(2), rs.getString(3),
                        rs.getBigDecimal(4), rs.getString(5), rs.getString(6),
                        rs.getString(7), rs.getBigDecimal(8)));
            }
        }
        return lista;
    }

    public static Producto buscarProducto(Connection c, int idProducto) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT id, referencia_comercial, descripcion, precio_venta, estado, modalidad, "
                        + "formato_envase, precision_pesada FROM producto WHERE id = ?")) {
            ps.setInt(1, idProducto);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new Producto(rs.getInt(1), rs.getString(2), rs.getString(3),
                        rs.getBigDecimal(4), rs.getString(5), rs.getString(6),
                        rs.getString(7), rs.getBigDecimal(8));
            }
        }
    }

    /** Inserta un producto y devuelve el id autogenerado por MySQL. */
    public static int insertarProducto(Connection c, String referencia, String descripcion,
                                       BigDecimal precioVenta, String modalidad,
                                       String formatoEnvase, BigDecimal precisionPesada) throws SQLException {
        String sql = "INSERT INTO producto (referencia_comercial, descripcion, precio_venta, "
                + "estado, modalidad, formato_envase, precision_pesada) VALUES (?, ?, ?, 'ACTIVO', ?, ?, ?)";
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, referencia);
            ps.setString(2, descripcion);
            ps.setBigDecimal(3, precioVenta);
            ps.setString(4, modalidad);
            ps.setString(5, formatoEnvase);
            ps.setBigDecimal(6, precisionPesada);
            ps.executeUpdate();
            return idGenerado(ps);
        }
    }

    /** El trigger trg_historial_precio escribe solo en historial cuando el precio cambia. */
    public static int cambiarPrecio(Connection c, int idProducto, BigDecimal precioNuevo) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "UPDATE producto SET precio_venta = ? WHERE id = ?")) {
            ps.setBigDecimal(1, precioNuevo);
            ps.setInt(2, idProducto);
            return ps.executeUpdate();
        }
    }

    public static List<HistorialPrecio> listarHistorial(Connection c, int idProducto) throws SQLException {
        List<HistorialPrecio> lista = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT id, id_producto, precio_anterior, precio_nuevo, fecha_cambio "
                        + "FROM historial_precio WHERE id_producto = ? ORDER BY fecha_cambio, id")) {
            ps.setInt(1, idProducto);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(new HistorialPrecio(rs.getInt(1), rs.getInt(2),
                            rs.getBigDecimal(3), rs.getBigDecimal(4), rs.getTimestamp(5)));
                }
            }
        }
        return lista;
    }

    // -------------------- ALTAS CONJUNTAS Y OPERACIONES VARIAS --------------------

    public static int insertarConfiguracion(Connection c, String codigo, String serie, String pie)
            throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO configuracion_facturacion (codigo_configuracion, serie_ticket, texto_pie) "
                        + "VALUES (?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, codigo);
            ps.setString(2, serie);
            ps.setString(3, pie);
            ps.executeUpdate();
            return idGenerado(ps);
        }
    }

    public static int insertarEstacion(Connection c, String codigo, String nombre, String direccion,
                                       String telefono, String email, LocalDate fechaApertura,
                                       String horaApertura, String horaCierre, boolean abierta24h,
                                       int idConfiguracion) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO estacion (codigo_interno, nombre_comercial, direccion, telefono, email, "
                        + "fecha_apertura, hora_apertura, hora_cierre, abierta_24h, id_configuracion) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, codigo);
            ps.setString(2, nombre);
            ps.setString(3, direccion);
            ps.setString(4, telefono);
            ps.setString(5, email);
            ps.setDate(6, Date.valueOf(fechaApertura));
            ps.setTime(7, Time.valueOf(horaApertura));
            ps.setTime(8, Time.valueOf(horaCierre));
            ps.setInt(9, abierta24h ? 1 : 0);
            ps.setInt(10, idConfiguracion);
            ps.executeUpdate();
            return idGenerado(ps);
        }
    }

    public static int insertarAcuerdo(Connection c, int idProveedor, int idProducto,
                                      String referenciaProveedor, BigDecimal precioCompra,
                                      int plazoEntregaDias) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO acuerdo_suministro (id_proveedor, id_producto, referencia_proveedor, "
                        + "precio_compra, plazo_entrega_dias) VALUES (?, ?, ?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, idProveedor);
            ps.setInt(2, idProducto);
            ps.setString(3, referenciaProveedor);
            ps.setBigDecimal(4, precioCompra);
            ps.setInt(5, plazoEntregaDias);
            ps.executeUpdate();
            return idGenerado(ps);
        }
    }

    public static int eliminarSurtidor(Connection c, int idSurtidor) throws SQLException {
        return ejecutarUpdate(c, "DELETE FROM surtidor WHERE id = ?", ps -> ps.setInt(1, idSurtidor));
    }

    public static int eliminarAcuerdo(Connection c, int idAcuerdo) throws SQLException {
        return ejecutarUpdate(c, "DELETE FROM acuerdo_suministro WHERE id = ?", ps -> ps.setInt(1, idAcuerdo));
    }

    public static int actualizarSupervisor(Connection c, int idEmpleado, Integer idSupervisor)
            throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "UPDATE empleado SET id_supervisor = ? WHERE id = ?")) {
            if (idSupervisor == null) {
                ps.setNull(1, java.sql.Types.INTEGER);
            } else {
                ps.setInt(1, idSupervisor);
            }
            ps.setInt(2, idEmpleado);
            return ps.executeUpdate();
        }
    }

    public static int insertarAsignacionFuncion(Connection c, int idEmpleado, String tipoFuncion,
                                                LocalDate inicio, LocalDate fin,
                                                BigDecimal limiteDevolucion) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO asignacion_funcion (id_empleado, tipo_funcion, fecha_inicio, fecha_fin, "
                        + "limite_devolucion) VALUES (?, ?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, idEmpleado);
            ps.setString(2, tipoFuncion);
            ps.setDate(3, Date.valueOf(inicio));
            ps.setDate(4, fin == null ? null : Date.valueOf(fin));
            ps.setBigDecimal(5, limiteDevolucion);
            ps.executeUpdate();
            return idGenerado(ps);
        }
    }

    public static int insertarCampana(Connection c, String codigo, String nombre, LocalDate inicio,
                                      LocalDate fin) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO campana (codigo_campana, nombre, fecha_inicio, fecha_fin) "
                        + "VALUES (?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, codigo);
            ps.setString(2, nombre);
            ps.setDate(3, Date.valueOf(inicio));
            ps.setDate(4, Date.valueOf(fin));
            ps.executeUpdate();
            return idGenerado(ps);
        }
    }

    // -------------------- VENTAS, LÍNEAS, PAGOS Y DEVOLUCIONES --------------------

    public static int crearVenta(Connection c, String referenciaTicket, int idEstacion,
                                 int idEmpleado, Integer idCliente) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO venta (referencia_ticket, fecha_hora, estado, id_estacion, id_empleado, id_cliente) "
                        + "VALUES (?, NOW(), 'ABIERTA', ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, referenciaTicket);
            ps.setInt(2, idEstacion);
            ps.setInt(3, idEmpleado);
            if (idCliente == null) {
                ps.setNull(4, java.sql.Types.INTEGER);
            } else {
                ps.setInt(4, idCliente);
            }
            ps.executeUpdate();
            return idGenerado(ps);
        }
    }

    public static int insertarLinea(Connection c, int idVenta, int numeroOrden, int idProducto,
                                    BigDecimal cantidad, BigDecimal precioUnitario,
                                    BigDecimal importeLinea) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO linea_venta (id_venta, numero_orden, id_producto, cantidad, "
                        + "precio_unitario_aplicado, importe_linea) VALUES (?, ?, ?, ?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, idVenta);
            ps.setInt(2, numeroOrden);
            ps.setInt(3, idProducto);
            ps.setBigDecimal(4, cantidad);
            ps.setBigDecimal(5, precioUnitario);
            ps.setBigDecimal(6, importeLinea);
            ps.executeUpdate();
            return idGenerado(ps);
        }
    }

    public static int actualizarEstadoVenta(Connection c, int idVenta, String estado) throws SQLException {
        return ejecutarUpdate(c, "UPDATE venta SET estado = ? WHERE id = ?", ps -> {
            ps.setString(1, estado);
            ps.setInt(2, idVenta);
        });
    }

    public static int insertarPago(Connection c, int idVenta, BigDecimal importe,
                                   String medioPago, String referenciaOperacion) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO pago (id_venta, fecha_hora, importe, medio_pago, referencia_operacion) "
                        + "VALUES (?, NOW(), ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, idVenta);
            ps.setBigDecimal(2, importe);
            ps.setString(3, medioPago);
            ps.setString(4, referenciaOperacion);
            ps.executeUpdate();
            return idGenerado(ps);
        }
    }

    public static int insertarDevolucion(Connection c, int idLineaVenta, int idEmpleado,
                                         BigDecimal cantidad, BigDecimal importe, String motivo,
                                         boolean aptaReventa) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO devolucion (id_linea_venta, id_empleado, fecha_hora, cantidad_devuelta, "
                        + "importe_reintegrado, motivo, apta_reventa) VALUES (?, ?, NOW(), ?, ?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, idLineaVenta);
            ps.setInt(2, idEmpleado);
            ps.setBigDecimal(3, cantidad);
            ps.setBigDecimal(4, importe);
            ps.setString(5, motivo);
            ps.setInt(6, aptaReventa ? 1 : 0);
            ps.executeUpdate();
            return idGenerado(ps);
        }
    }

    /**
     * EJEMPLO DE MAPEO OBJETO-RELACIONAL (RA2.g y RA2.h):
     * Una única consulta con JOIN devuelve filas repetidas: si un ticket tiene
     * 2 líneas y 1 pago, aparecen 2 filas (una por línea) y el pago se repetiría.
     * Para no duplicar objetos se guarda cada entidad en un Map por su id y
     * luego se añaden las listas al objeto Venta.
     */
    public static Venta buscarVentaConDetalle(Connection c, int idVenta) throws SQLException {
        String sql = "SELECT v.id, v.referencia_ticket, v.fecha_hora, v.estado, v.id_estacion, "
                + "v.id_empleado, v.id_cliente, "
                + "l.id, l.numero_orden, l.id_producto, p.descripcion, l.cantidad, "
                + "l.precio_unitario_aplicado, l.importe_linea, "
                + "pg.id, pg.fecha_hora, pg.importe, pg.medio_pago, pg.referencia_operacion "
                + "FROM venta v "
                + "LEFT JOIN linea_venta l ON l.id_venta = v.id "
                + "LEFT JOIN producto p ON p.id = l.id_producto "
                + "LEFT JOIN pago pg ON pg.id_venta = v.id "
                + "WHERE v.id = ? ORDER BY l.numero_orden, pg.id";

        Map<Integer, LineaVenta> lineas = new LinkedHashMap<>();
        Map<Integer, Pago> pagos = new LinkedHashMap<>();
        Venta venta = null;

        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, idVenta);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    if (venta == null) {
                        Integer idCliente = (Integer) rs.getObject(7);
                        venta = new Venta(rs.getInt(1), rs.getString(2), rs.getTimestamp(3),
                                rs.getString(4), rs.getInt(5), rs.getInt(6), idCliente);
                    }
                    int idLinea = rs.getInt(8);
                    if (idLinea != 0 && !lineas.containsKey(idLinea)) {
                        lineas.put(idLinea, new LineaVenta(idLinea, idVenta, rs.getInt(9),
                                rs.getInt(10), rs.getString(11), rs.getBigDecimal(12),
                                rs.getBigDecimal(13), rs.getBigDecimal(14)));
                    }
                    int idPago = rs.getInt(15);
                    if (idPago != 0 && !pagos.containsKey(idPago)) {
                        Timestamp fecha = rs.getTimestamp(16);
                        pagos.put(idPago, new Pago(idPago, idVenta, fecha,
                                rs.getBigDecimal(17), rs.getString(18), rs.getString(19)));
                    }
                }
            }
        }
        if (venta != null) {
            venta.getLineas().addAll(lineas.values());
            venta.getPagos().addAll(pagos.values());
        }
        return venta;
    }

    // -------------------- ALTAS Y CAMBIOS DE ENTIDADES MAESTRAS --------------------

    public static int insertarCliente(Connection c, String codigo, String nombre,
                                      String telefono, String email) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO cliente (codigo_cliente, nombre, telefono, email) VALUES (?, ?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, codigo);
            ps.setString(2, nombre);
            ps.setString(3, telefono);
            ps.setString(4, email);
            ps.executeUpdate();
            return idGenerado(ps);
        }
    }

    public static int insertarTarjeta(Connection c, String numero, LocalDate fechaEmision,
                                      LocalDate fechaAsignacion, int idCliente) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO tarjeta_fidelizacion (numero_tarjeta, fecha_emision, fecha_asignacion, id_cliente) "
                        + "VALUES (?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, numero);
            ps.setDate(2, Date.valueOf(fechaEmision));
            ps.setDate(3, Date.valueOf(fechaAsignacion));
            ps.setInt(4, idCliente);
            ps.executeUpdate();
            return idGenerado(ps);
        }
    }

    public static int insertarProveedor(Connection c, String codigo, String nif,
                                        String razonSocial, String telefono, String email) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO proveedor (codigo_interno, nif, razon_social, telefono, email) "
                        + "VALUES (?, ?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, codigo);
            ps.setString(2, nif);
            ps.setString(3, razonSocial);
            ps.setString(4, telefono);
            ps.setString(5, email);
            ps.executeUpdate();
            return idGenerado(ps);
        }
    }

    public static int insertarSurtidor(Connection c, String codigoEquipo, int numeroVisible,
                                       String tipoCombustible, String estado, int idEstacion) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO surtidor (codigo_equipo, numero_visible, tipo_combustible, estado_servicio, id_estacion) "
                        + "VALUES (?, ?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, codigoEquipo);
            ps.setInt(2, numeroVisible);
            ps.setString(3, tipoCombustible);
            ps.setString(4, estado);
            ps.setInt(5, idEstacion);
            ps.executeUpdate();
            return idGenerado(ps);
        }
    }

    public static int insertarIncidencia(Connection c, String referencia, String descripcion,
                                         int idEstacion, Integer idEmpleado) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO incidencia (referencia, descripcion, fecha_apertura, estado, id_estacion, "
                        + "id_empleado_responsable) VALUES (?, ?, NOW(), 'ABIERTA', ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, referencia);
            ps.setString(2, descripcion);
            ps.setInt(3, idEstacion);
            if (idEmpleado == null) {
                ps.setNull(4, java.sql.Types.INTEGER);
            } else {
                ps.setInt(4, idEmpleado);
            }
            ps.executeUpdate();
            return idGenerado(ps);
        }
    }

    public static int actualizarEstadoIncidencia(Connection c, int idIncidencia, String estado)
            throws SQLException {
        return ejecutarUpdate(c, "UPDATE incidencia SET estado = ? WHERE id = ?", ps -> {
            ps.setString(1, estado);
            ps.setInt(2, idIncidencia);
        });
    }

    public static int anularVenta(Connection c, int idVenta) throws SQLException {
        return ejecutarUpdate(c,
                "UPDATE venta SET estado = 'ANULADA' WHERE id = ? AND estado = 'ABIERTA'",
                ps -> ps.setInt(1, idVenta));
    }

    public static int insertarInscripcionCampana(Connection c, int idCliente, int idCampana,
                                                 LocalDate fechaInscripcion) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO inscripcion_campana (id_cliente, id_campana, fecha_inscripcion) "
                        + "VALUES (?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, idCliente);
            ps.setInt(2, idCampana);
            ps.setDate(3, Date.valueOf(fechaInscripcion));
            ps.executeUpdate();
            return idGenerado(ps);
        }
    }

    public static int contarEntero(Connection c, String sql, int parametro) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, parametro);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    /** Listados genéricos de solo lectura para mostrar tablas en el menú. */
    public static List<String> listarTexto(Connection c, String sql) throws SQLException {
        List<String> filas = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            int columnas = rs.getMetaData().getColumnCount();
            while (rs.next()) {
                StringBuilder sb = new StringBuilder();
                for (int i = 1; i <= columnas; i++) {
                    if (i > 1) {
                        sb.append(" | ");
                    }
                    sb.append(rs.getString(i));
                }
                filas.add(sb.toString());
            }
        }
        return filas;
    }

    // ---- Pequeñas ayudas ----

    private static int idGenerado(PreparedStatement ps) throws SQLException {
        try (ResultSet claves = ps.getGeneratedKeys()) {
            if (!claves.next()) {
                throw new SQLException("MySQL no devolvió el id generado");
            }
            return claves.getInt(1);
        }
    }

    @FunctionalInterface
    private interface Parametros {
        void aplicar(PreparedStatement ps) throws SQLException;
    }

    private static int ejecutarUpdate(Connection c, String sql, Parametros parametros) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            parametros.aplicar(ps);
            return ps.executeUpdate();
        }
    }
}
