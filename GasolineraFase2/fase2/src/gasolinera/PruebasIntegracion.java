package gasolinera;

import gasolinera.modelo.HistorialPrecio;
import gasolinera.modelo.Venta;
import org.junit.Before;
import org.junit.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;

import static org.junit.Assert.*;

/**
 * Extras opcionales: batería de pruebas de integración con JUnit 4 sobre
 * la base de datos de pruebas (gasolinera_test).
 * @Before vuelve a preparar la BD antes de CADA test, así el orden no importa.
 *
 * Uso: java -cp "fase2/lib/*;fase2/out" org.junit.runner.JUnitCore gasolinera.PruebasIntegracion
 */
public class PruebasIntegracion {

    @Before
    public void reiniciarBaseDeDatos() throws SQLException {
        PrepararBD.preparar();
    }

    @Test
    public void altaConjuntaCreaEstacionYConfiguracion() throws SQLException {
        String mensaje = Servicios.altaEstacionConConfiguracion(
                "EST-NOR-02", "Estación Norte", "CONF-02", "B");
        assertTrue(mensaje.contains("Alta conjunta OK"));
        try (Connection c = ConexionMySQL.abrir()) {
            assertEquals(2, GasolineraDAO.listarTexto(c,
                    "SELECT id FROM configuracion_facturacion").size());
            assertEquals(2, GasolineraDAO.listarTexto(c, "SELECT id FROM estacion").size());
        }
    }

    @Test
    public void transaccionConFalloSinDejarDatosAMedias() throws SQLException {
        int productosAntes = Servicios.listarProductos().size();
        try {
            Servicios.altaProductoConAcuerdo("PROD-ERR", "Precio compra negativo",
                    new BigDecimal("10.000"), "ENVASADO", "Caja", null,
                    1, new BigDecimal("-1.000"), 2);
            fail("Debía fallar por CHECK chk_precio_compra");
        } catch (ReglaException esperado) {
            assertEquals(productosAntes, Servicios.listarProductos().size());
        }
    }

    @Test
    public void bajaDelUltimoSurtidorSeRechaza() throws SQLException {
        // Al principio hay 2 surtidores (1 y 2): se puede borrar uno...
        assertEquals("Surtidor 2 dado de baja", Servicios.bajaSurtidor(2));
        // ...pero una vez queda solo el 1, borrarlo debe rechazarse
        try {
            Servicios.bajaSurtidor(1);
            fail("Tras borrar el 2, el 1 pasa a ser el último");
        } catch (ReglaException esperado) {
            assertTrue(esperado.getMessage().contains("último surtidor"));
        }
    }

    @Test
    public void bajaDelUltimoAcuerdoSeRechaza() throws SQLException {
        try {
            Servicios.bajaAcuerdo(1);
            fail("El acuerdo 1 es el último del proveedor 1 y del producto 1");
        } catch (ReglaException esperado) {
            assertTrue(esperado.getMessage().contains("último acuerdo"));
        }
    }

    @Test
    public void cicloDeSupervisionSeRechaza() throws SQLException {
        try {
            Servicios.asignarSupervisor(1, 2); // 1 -> 2 -> 1 sería un ciclo
            fail("Debía rechazarse el ciclo");
        } catch (ReglaException esperado) {
            assertTrue(esperado.getMessage().contains("ciclo"));
        }
        try {
            Servicios.asignarSupervisor(1, 1);
            fail("Nadie puede supervisarse a sí mismo");
        } catch (ReglaException esperado) {
            assertTrue(esperado.getMessage().contains("propio supervisor"));
        }
    }

    @Test
    public void solapamientoDePeriodosSeRechaza() throws SQLException {
        try {
            Servicios.crearCampana("CAMP-02", "Solapada",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 9, 1));
            fail("Solapa con CAMP-01 (junio-agosto 2026)");
        } catch (ReglaException esperado) {
            assertTrue(esperado.getMessage().contains("solapa"));
        }
        assertTrue(Servicios.crearCampana("CAMP-02", "Sin solape",
                LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30)).contains("registrada"));

        try {
            Servicios.asignarFuncion(2, "CAJERO",
                    LocalDate.of(2026, 1, 1), null, new BigDecimal("100.00"));
            fail("El empleado 2 ya tiene una función abierta desde 2023");
        } catch (ReglaException esperado) {
            assertTrue(esperado.getMessage().contains("solapa"));
        }
    }

    @Test
    public void triggerHistorialPrecioYNoDuplicados() throws SQLException {
        int antes = contar("SELECT COUNT(*) FROM historial_precio WHERE id_producto = 1");
        HistorialPrecio h = Servicios.cambiarPrecio(1, new BigDecimal("1.719"));
        assertNotNull(h);
        assertEquals(new BigDecimal("1.659"), h.getPrecioAnterior());
        assertEquals(new BigDecimal("1.719"), h.getPrecioNuevo());
        assertNotNull(h.getFechaCambio());
        assertEquals(antes + 1, contar("SELECT COUNT(*) FROM historial_precio WHERE id_producto = 1"));

        // Guardar el mismo precio NO añade fila
        Servicios.cambiarPrecio(1, new BigDecimal("1.719"));
        assertEquals(antes + 1, contar("SELECT COUNT(*) FROM historial_precio WHERE id_producto = 1"));

        // Cambiar solo la descripción (simula herramienta SQL externa) NO añade fila
        try (Connection c = ConexionMySQL.abrir(); Statement st = c.createStatement()) {
            st.executeUpdate("UPDATE producto SET descripcion = 'Otra descripción' WHERE id = 1");
        }
        assertEquals(antes + 1, contar("SELECT COUNT(*) FROM historial_precio WHERE id_producto = 1"));
    }

    @Test
    public void rollbackReviertePrecioEHistorial() throws SQLException {
        int historialAntes = contar("SELECT COUNT(*) FROM historial_precio WHERE id_producto = 1");
        try (Connection c = ConexionMySQL.abrir()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                st.executeUpdate("UPDATE producto SET precio_venta = 1.800 WHERE id = 1");
            }
            assertEquals(historialAntes + 1, contar(c, "SELECT COUNT(*) FROM historial_precio WHERE id_producto = 1"));
            c.rollback();
        }
        assertEquals(new BigDecimal("1.659"), precioProducto(1));
        assertEquals(historialAntes, contar("SELECT COUNT(*) FROM historial_precio WHERE id_producto = 1"));
    }

    @Test
    public void ticketAnteriorConservaElPrecioCobrado() throws SQLException {
        Servicios.cambiarPrecio(1, new BigDecimal("2.000"));
        try (Connection c = ConexionMySQL.abrir()) {
            List<String> filas = GasolineraDAO.listarTexto(c,
                    "SELECT precio_unitario_aplicado FROM linea_venta WHERE id_venta = 1 AND id_producto = 1");
            assertEquals("1.659", filas.get(0));
        }
    }

    @Test
    public void sumaDePagosNoSuperaElTotalDelTicket() throws SQLException {
        // Ticket 1 ya está pagado del todo (96.35 de 96.35)
        try {
            Servicios.registrarPago(1, new BigDecimal("0.01"), "EFECTIVO", null);
            fail("No se puede cobrar de más");
        } catch (ReglaException esperado) {
            assertTrue(esperado.getMessage().contains("supera el total"));
        }
        int idVenta = Servicios.crearVenta("TICK-NUEVO", 1, 2, 1);
        Servicios.anadirLineaVenta(idVenta, 1, new BigDecimal("40.000")); // 66.36 €
        Servicios.registrarPago(idVenta, new BigDecimal("40.00"), "TARJETA", "TX-1");
        Servicios.registrarPago(idVenta, new BigDecimal("26.36"), "EFECTIVO", null);
        Venta v = Servicios.verTicket(idVenta);
        assertEquals("PAGADA", v.getEstado());
        assertEquals(new BigDecimal("66.36"), v.totalPagado());
    }

    @Test
    public void devolucionesAcumuladasNoSuperanLaLinea() throws SQLException {
        // Línea 2 del ticket 1 ya tiene devuelta su única unidad
        try {
            Servicios.registrarDevolucion(2, 1, new BigDecimal("0.500"), "Exceso", false);
            fail("No quedan unidades por devolver");
        } catch (ReglaException esperado) {
            assertTrue(esperado.getMessage().contains("ya se devolvieron"));
        }
        int idVenta = Servicios.crearVenta("TICK-DEV", 1, 2, 1);
        int idLinea = Servicios.anadirLineaVenta(idVenta, 3, new BigDecimal("10.000"));
        Servicios.registrarDevolucion(idLinea, 1, new BigDecimal("6.000"), "Primera", false);
        try {
            Servicios.registrarDevolucion(idLinea, 1, new BigDecimal("6.000"), "Segunda", false);
            fail("6 + 6 > 10 unidades");
        } catch (ReglaException esperado) {
            assertTrue(esperado.getMessage().contains("ya se devolvieron"));
        }
        assertEquals(1, contar("SELECT COUNT(*) FROM devolucion WHERE id_linea_venta = " + idLinea));
    }

    @Test
    public void devolucionesSimultaneasSoloRegistranUna() throws SQLException {
        String informe = Servicios.demoDevolucionesSimultaneas();
        assertTrue(informe, informe.contains("RECHAZADA"));
        assertTrue(informe, informe.contains("Total devuelto en MySQL: 6.000"));
    }

    @Test
    public void procedimientoAlmacenadoDevuelveResumenDelTicket() throws SQLException {
        String resumen = Servicios.resumenTicketProcedimiento(1);
        assertTrue(resumen, resumen.contains("96.35"));
        assertTrue(resumen, resumen.contains("PAGADA"));
    }

    @Test
    public void mapeoObjetoRelacionalNoDuplicaLineasNiPagos() throws SQLException {
        Venta v = Servicios.verTicket(1);
        assertEquals(2, v.getLineas().size());
        assertEquals(1, v.getPagos().size()); // el pago NO se repite por cada línea del JOIN
        assertEquals(new BigDecimal("96.35"), v.totalLineas());
    }

    @Test
    public void altaConjuntaClienteYTarjeta() throws SQLException {
        String mensaje = Servicios.altaClienteConTarjeta("CLI-003", "Lucía Soto",
                "699000111", "lucia@email.com", "TF-003");
        assertTrue(mensaje.contains("Alta conjunta OK"));
        try (Connection c = ConexionMySQL.abrir()) {
            assertEquals(3, GasolineraDAO.listarTexto(c, "SELECT id FROM cliente").size());
            assertEquals(3, GasolineraDAO.listarTexto(c, "SELECT id FROM tarjeta_fidelizacion").size());
        }
    }

    @Test
    public void anulacionDeVentaSoloSiNoTienePagosNiDevoluciones() throws SQLException {
        try {
            Servicios.anularVenta(1); // ticket 1 ya tiene pago y devolución
            fail("No se puede anular un ticket con pagos");
        } catch (ReglaException esperado) {
            assertTrue(esperado.getMessage().contains("pagos o devoluciones"));
        }
        int idVenta = Servicios.crearVenta("TICK-ANULAR", 1, 2, null);
        assertEquals("Venta " + idVenta + " anulada", Servicios.anularVenta(idVenta));
        try {
            Servicios.registrarPago(idVenta, new BigDecimal("1.00"), "EFECTIVO", null);
            fail("No se puede cobrar una venta anulada (Java y trigger la rechazan)");
        } catch (ReglaException esperado) {
            assertTrue(esperado.getMessage().contains("ANULADA"));
        }
    }

    @Test
    public void inscripcionEnCampanaFueraDePeriodoSeRechaza() throws SQLException {
        try {
            Servicios.inscribirEnCampana(2, 1, LocalDate.of(2026, 9, 1));
            fail("CAMP-01 termina el 31-08-2026");
        } catch (ReglaException esperado) {
            assertTrue(esperado.getMessage().contains("fuera del periodo"));
        }
        assertTrue(Servicios.inscribirEnCampana(2, 1, LocalDate.of(2026, 6, 10))
                .contains("registrada"));
    }

    private static int contar(String sql) throws SQLException {
        try (Connection c = ConexionMySQL.abrir()) {
            return contar(c, sql);
        }
    }

    private static int contar(Connection c, String sql) throws SQLException {
        List<String> filas = GasolineraDAO.listarTexto(c, sql);
        return Integer.parseInt(filas.get(0));
    }

    private static BigDecimal precioProducto(int idProducto) throws SQLException {
        try (Connection c = ConexionMySQL.abrir()) {
            return GasolineraDAO.buscarProducto(c, idProducto).getPrecioVenta();
        }
    }
}
