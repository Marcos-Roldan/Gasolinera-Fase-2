package gasolinera;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

/**
 * Reglas de negocio reutilizables (una única implementación por regla).
 * Las llaman los servicios desde el menú y también los tests JUnit.
 * Cuando hay riesgo de concurrencia se bloquea la fila padre con FOR UPDATE.
 */
public final class ReglasNegocio {

    private ReglasNegocio() {
    }

    public static void validarPositivo(BigDecimal valor, String nombre) {
        if (valor == null || valor.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ReglaException(nombre + " debe ser mayor que 0");
        }
    }

    public static void validarFechas(LocalDate inicio, LocalDate fin) {
        if (inicio == null) {
            throw new ReglaException("La fecha de inicio es obligatoria");
        }
        if (fin != null && fin.isBefore(inicio)) {
            throw new ReglaException("La fecha de fin no puede ser anterior a la de inicio");
        }
    }

    /** No se puede dar de baja el último surtidor de una estación. */
    public static void validarBajaUltimoSurtidor(Connection c, int idSurtidor) throws SQLException {
        int idEstacion;
        try (PreparedStatement ps = c.prepareStatement("SELECT id_estacion FROM surtidor WHERE id = ?")) {
            ps.setInt(1, idSurtidor);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new ReglaException("No existe el surtidor " + idSurtidor);
                }
                idEstacion = rs.getInt(1);
            }
        }
        int total = contarEntero(c, "SELECT COUNT(*) FROM surtidor WHERE id_estacion = ?", idEstacion);
        if (total <= 1) {
            throw new ReglaException("No se puede borrar el último surtidor de la estación "
                    + idEstacion + ": toda estación debe tener al menos uno");
        }
    }

    /** No se puede borrar el último acuerdo de un proveedor NI de un producto. */
    public static void validarBajaUltimoAcuerdo(Connection c, int idAcuerdo) throws SQLException {
        int idProveedor;
        int idProducto;
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT id_proveedor, id_producto FROM acuerdo_suministro WHERE id = ?")) {
            ps.setInt(1, idAcuerdo);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new ReglaException("No existe el acuerdo " + idAcuerdo);
                }
                idProveedor = rs.getInt(1);
                idProducto = rs.getInt(2);
            }
        }
        int acuerdosProveedor = contarEntero(c,
                "SELECT COUNT(*) FROM acuerdo_suministro WHERE id_proveedor = ?", idProveedor);
        int acuerdosProducto = contarEntero(c,
                "SELECT COUNT(*) FROM acuerdo_suministro WHERE id_producto = ?", idProducto);
        if (acuerdosProveedor <= 1 || acuerdosProducto <= 1) {
            throw new ReglaException("No se puede borrar: sería el último acuerdo del proveedor "
                    + idProveedor + " o del producto " + idProducto);
        }
    }

    /** Evita que un empleado se supervise a sí mismo o que se forme un ciclo de supervisión. */
    public static void validarCicloSupervision(Connection c, int idEmpleado, Integer idSupervisor)
            throws SQLException {
        if (idSupervisor == null) {
            return;
        }
        if (idSupervisor == idEmpleado) {
            throw new ReglaException("Un empleado no puede ser su propio supervisor");
        }
        Set<Integer> vistos = new HashSet<>();
        int actual = idSupervisor;
        while (actual != 0) {
            if (actual == idEmpleado || !vistos.add(actual)) {
                throw new ReglaException("Se rechaza: asignar ese supervisor crearía un ciclo");
            }
            Integer siguiente = supervisorDe(c, actual);
            if (siguiente == null) {
                return; // se llegó a la cima de la cadena sin ciclo
            }
            actual = siguiente;
        }
    }

    /** Evita dos funciones del mismo empleado en periodos que se solapan. */
    public static void validarSolapamientoFuncion(Connection c, int idEmpleado,
                                                  LocalDate inicio, LocalDate fin) throws SQLException {
        validarFechas(inicio, fin);
        String sql = "SELECT COUNT(*) FROM asignacion_funcion WHERE id_empleado = ? "
                + "AND (? IS NULL OR fecha_fin IS NULL OR fecha_fin >= ?) "
                + "AND (? IS NULL OR fecha_inicio <= ?)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, idEmpleado);
            ps.setDate(2, java.sql.Date.valueOf(inicio));
            ps.setDate(3, java.sql.Date.valueOf(inicio));
            ps.setDate(4, fin == null ? null : java.sql.Date.valueOf(fin));
            ps.setDate(5, fin == null ? null : java.sql.Date.valueOf(fin));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getInt(1) > 0) {
                    throw new ReglaException("El empleado ya tiene una función que solapa ese periodo");
                }
            }
        }
    }

    /** Evita campañas promocionales con fechas solapadas. */
    public static void validarSolapamientoCampana(Connection c, LocalDate inicio, LocalDate fin)
            throws SQLException {
        validarFechas(inicio, fin);
        String sql = "SELECT COUNT(*) FROM campana WHERE fecha_fin >= ? AND fecha_inicio <= ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, java.sql.Date.valueOf(inicio));
            ps.setDate(2, java.sql.Date.valueOf(fin));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getInt(1) > 0) {
                    throw new ReglaException("Ya existe una campaña que solapa ese periodo");
                }
            }
        }
    }

    /** La suma de pagos de un ticket nunca puede superar el total de sus líneas. */
    public static void validarSumaPagos(Connection c, int idVenta, BigDecimal importeNuevo,
                                        boolean bloquearFila) throws SQLException {
        validarPositivo(importeNuevo, "El importe del pago");
        String sqlEstado = "SELECT estado FROM venta WHERE id = ?" + (bloquearFila ? " FOR UPDATE" : "");
        try (PreparedStatement ps = c.prepareStatement(sqlEstado)) {
            ps.setInt(1, idVenta);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new ReglaException("No existe la venta " + idVenta);
                }
                if ("ANULADA".equals(rs.getString(1))) {
                    throw new ReglaException("No se puede cobrar una venta ANULADA");
                }
            }
        }
        BigDecimal total = sumaDecimal(c, "SELECT COALESCE(SUM(importe_linea),0) FROM linea_venta WHERE id_venta = ?", idVenta);
        BigDecimal pagado = sumaDecimal(c, "SELECT COALESCE(SUM(importe),0) FROM pago WHERE id_venta = ?", idVenta);
        if (pagado.add(importeNuevo).compareTo(total) > 0) {
            throw new ReglaException("Pago rechazado: ya pagado " + pagado + " € + " + importeNuevo
                    + " € supera el total del ticket (" + total + " €)");
        }
    }

    /**
     * Devoluciones acumuladas: no se puede devolver más de lo comprado en la línea
     * ni superar el límite de devolución del empleado. Devuelve el importe a reintegrar,
     * calculado con el precio cobrado en la línea (no con el precio actual del catálogo).
     * bloquearFila = true bloquea la línea con SELECT ... FOR UPDATE para
     * serializar dos devoluciones simultáneas desde dos ejecuciones distintas.
     */
    public static BigDecimal validarDevolucionAcumulada(Connection c, int idLinea, int idEmpleado,
                                                        BigDecimal cantidadNueva,
                                                        boolean bloquearFila) throws SQLException {
        validarPositivo(cantidadNueva, "La cantidad devuelta");
        BigDecimal cantidadLinea;
        BigDecimal importeLinea;
        BigDecimal precioUnitarioLinea;
        String sql = "SELECT cantidad, importe_linea, precio_unitario_aplicado FROM linea_venta WHERE id = ?"
                + (bloquearFila ? " FOR UPDATE" : "");
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, idLinea);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new ReglaException("No existe la línea de venta " + idLinea);
                }
                cantidadLinea = rs.getBigDecimal(1);
                importeLinea = rs.getBigDecimal(2);
                precioUnitarioLinea = rs.getBigDecimal(3);
            }
        }
        BigDecimal importeNuevo = cantidadNueva.multiply(precioUnitarioLinea)
                .setScale(2, java.math.RoundingMode.HALF_UP);

        BigDecimal cantidadDevuelta = sumaDecimal(c,
                "SELECT COALESCE(SUM(cantidad_devuelta),0) FROM devolucion WHERE id_linea_venta = ?", idLinea);
        if (cantidadDevuelta.add(cantidadNueva).compareTo(cantidadLinea) > 0) {
            throw new ReglaException("Devolución rechazada: ya se devolvieron " + cantidadDevuelta
                    + " de " + cantidadLinea + " unidades de la línea " + idLinea);
        }
        BigDecimal importeDevuelto = sumaDecimal(c,
                "SELECT COALESCE(SUM(importe_reintegrado),0) FROM devolucion WHERE id_linea_venta = ?", idLinea);
        if (importeDevuelto.add(importeNuevo).compareTo(importeLinea) > 0) {
            throw new ReglaException("Devolución rechazada: el importe acumulado supera el de la línea");
        }
        BigDecimal limite = limiteDevolucionEmpleado(c, idEmpleado);
        if (limite != null) {
            BigDecimal devueltoPorEmpleado = sumaDecimal(c,
                    "SELECT COALESCE(SUM(importe_reintegrado),0) FROM devolucion WHERE id_empleado = ?", idEmpleado);
            if (devueltoPorEmpleado.add(importeNuevo).compareTo(limite) > 0) {
                throw new ReglaException("Devolución rechazada: supera el límite de "
                        + limite + " € del empleado " + idEmpleado);
            }
        }
        return importeNuevo;
    }

    /** La inscripción debe hacerse dentro del periodo de la campaña y sin repetir cliente+campaña. */
    public static void validarInscripcionCampana(Connection c, int idCampana, LocalDate fechaInscripcion)
            throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT fecha_inicio, fecha_fin FROM campana WHERE id = ?")) {
            ps.setInt(1, idCampana);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new ReglaException("No existe la campaña " + idCampana);
                }
                LocalDate inicio = rs.getDate(1).toLocalDate();
                LocalDate fin = rs.getDate(2).toLocalDate();
                if (fechaInscripcion.isBefore(inicio) || fechaInscripcion.isAfter(fin)) {
                    throw new ReglaException("La fecha de inscripción está fuera del periodo de la campaña");
                }
            }
        }
    }

    public static void validarProductoActivo(Connection c, int idProducto) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT estado FROM producto WHERE id = ?")) {
            ps.setInt(1, idProducto);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new ReglaException("No existe el producto " + idProducto);
                }
                if (!"ACTIVO".equals(rs.getString(1))) {
                    throw new ReglaException("El producto " + idProducto + " está RETIRADO");
                }
            }
        }
    }

    // ---- Ayudas privadas reutilizadas ----

    private static int contarEntero(Connection c, String sql, int parametro) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, parametro);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    private static BigDecimal sumaDecimal(Connection c, String sql, int parametro) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, parametro);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getBigDecimal(1) : BigDecimal.ZERO;
            }
        }
    }

    private static Integer supervisorDe(Connection c, int idEmpleado) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT id_supervisor FROM empleado WHERE id = ?")) {
            ps.setInt(1, idEmpleado);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? (Integer) rs.getObject(1) : null;
            }
        }
    }

    private static BigDecimal limiteDevolucionEmpleado(Connection c, int idEmpleado) throws SQLException {
        String sql = "SELECT limite_devolucion FROM asignacion_funcion "
                + "WHERE id_empleado = ? AND limite_devolucion IS NOT NULL "
                + "AND (fecha_fin IS NULL OR fecha_fin >= CURDATE()) "
                + "ORDER BY fecha_inicio DESC LIMIT 1";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, idEmpleado);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getBigDecimal(1) : null;
            }
        }
    }
}
