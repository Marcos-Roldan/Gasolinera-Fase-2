package gasolinera;

import gasolinera.modelo.HistorialPrecio;
import gasolinera.modelo.Producto;
import gasolinera.modelo.Venta;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/**
 * Extra opcional: interfaz gráfica de escritorio con Swing (hasta 1 punto).
 * Se añade al menú de terminal sin sustituirlo y REUTILIZA los mismos
 * servicios (Servicios, ReglasNegocio, GasolineraDAO): aquí no hay SQL
 * ni reglas de negocio duplicadas, solo formularios y mensajes.
 *
 * Nota para clase: las llamadas se hacen en el evento de cada botón para
 * mantener el ejemplo sencillo; en una aplicación grande se usaría SwingWorker
 * para no bloquear la ventana mientras espera a MySQL.
 */
public final class VentanaGasolinera extends JFrame {

    private final JTextArea consola = new JTextArea(8, 80);

    // Campos reutilizados entre pestañas
    private final JTextField idProducto = new JTextField("1", 8);
    private final JTextField nuevoPrecio = new JTextField("1.719", 10);
    private final JTextField idVenta = new JTextField("1", 8);
    private final JTextField idLinea = new JTextField("1", 8);
    private final JTextField idEmpleado = new JTextField("2", 8);
    private final JTextField cantidad = new JTextField("2", 8);
    private final JTextField importe = new JTextField("10.00", 10);
    private final JTextField motivo = new JTextField("Devolución en tienda", 20);

    public VentanaGasolinera() {
        super("Gasolinera Fase 2 — MySQL + JDBC (interfaz Swing)");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        JTabbedPane pestañas = new JTabbedPane();
        pestañas.addTab("Catálogo y precios", panelCatalogo());
        pestañas.addTab("Tickets y pagos", panelVentas());
        pestañas.addTab("Devoluciones", panelDevoluciones());
        pestañas.addTab("Gestión y demos", panelGestion());

        consola.setEditable(false);
        consola.setLineWrap(true);
        consola.setWrapStyleWord(true);
        JPanel pie = new JPanel(new BorderLayout());
        pie.setBorder(BorderFactory.createTitledBorder("Resultados"));
        pie.add(new JScrollPane(consola), BorderLayout.CENTER);

        setLayout(new BorderLayout(8, 8));
        add(pestañas, BorderLayout.CENTER);
        add(pie, BorderLayout.SOUTH);
        setSize(900, 700);
        setLocationRelativeTo(null);
        escribir("Interfaz Swing lista. Usa los mismos servicios que el menú de terminal.");
    }

    // -------------------- PESTAÑA 1: CATÁLOGO Y PRECIOS --------------------

    private JPanel panelCatalogo() {
        JPanel p = new JPanel(new BorderLayout(8, 8));
        p.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel form = new JPanel(new GridLayout(0, 2, 8, 8));
        JTextField ref = new JTextField("PROD-NUEVO", 15);
        JTextField desc = new JTextField("Producto de prueba", 20);
        JTextField precioVenta = new JTextField("5.000", 10);
        JTextField modalidad = new JTextField("ENVASADO", 12);
        JTextField envase = new JTextField("Botella 1L", 15);
        JTextField idProv = new JTextField("2", 8);
        JTextField precioCompra = new JTextField("3.500", 10);
        JTextField plazo = new JTextField("3", 6);

        form.add(etiqueta("Listado"));
        form.add(boton("Listar productos", () ->
                resultadoLista(Servicios.listarProductos())));
        form.add(etiqueta("Cambiar precio (dispara trg_historial_precio)"));
        form.add(fila(idProducto, nuevoPrecio));
        form.add(etiqueta("Acciones de precio"));
        form.add(fila(
                boton("Cambiar precio", () -> {
                    HistorialPrecio h = Servicios.cambiarPrecio(
                            entero(idProducto), decimal(nuevoPrecio));
                    return "Trigger historial: " + (h == null ? "(sin cambio)" : h);
                }),
                boton("Ver historial", () -> {
                    try (Connection c = ConexionMySQL.abrir()) {
                        return unir(GasolineraDAO.listarHistorial(c, entero(idProducto)));
                    }
                }),
                boton("Cambiar y deshacer (ROLLBACK)", () ->
                        Servicios.cambiarPrecioConRollbackDemo(
                                entero(idProducto), decimal(nuevoPrecio)))));
        form.add(etiqueta("Alta conjunta: producto + acuerdo"));
        form.add(fila(etiqueta("Referencia"), ref));
        form.add(etiqueta("Descripción / modalidad"));
        form.add(fila(desc, modalidad));
        form.add(etiqueta("Precio venta / envase"));
        form.add(fila(precioVenta, envase));
        form.add(etiqueta("id_proveedor / precio compra / plazo"));
        form.add(fila(idProv, precioCompra, plazo));
        form.add(etiqueta(""));
        form.add(boton("Dar de alta producto + acuerdo (transacción)", () ->
                Servicios.altaProductoConAcuerdo(texto(ref), texto(desc),
                        decimal(precioVenta), texto(modalidad).toUpperCase(),
                        texto(envase).isEmpty() ? null : texto(envase), null,
                        entero(idProv), decimal(precioCompra), entero(plazo))));

        p.add(new JScrollPane(form), BorderLayout.CENTER);
        return p;
    }

    // -------------------- PESTAÑA 2: TICKETS Y PAGOS --------------------

    private JPanel panelVentas() {
        JPanel p = new JPanel(new BorderLayout(8, 8));
        p.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel form = new JPanel(new GridLayout(0, 2, 8, 8));
        JTextField refTicket = new JTextField("TICK-SWING", 15);
        JTextField idEstacion = new JTextField("1", 6);
        JTextField idCliente = new JTextField("1", 6);
        JTextField idProductoLinea = new JTextField("1", 6);
        JTextField cantLinea = new JTextField("10", 8);
        JTextField medio = new JTextField("TARJETA", 12);
        JTextField refOperacion = new JTextField("TX-SWING", 12);

        form.add(etiqueta("Ver ticket (mapeo objeto-relacional)"));
        form.add(fila(idVenta,
                boton("Ver ticket", () -> Servicios.verTicket(entero(idVenta)).toString()),
                boton("Resumen (procedimiento almacenado)", () ->
                        Servicios.resumenTicketProcedimiento(entero(idVenta)))));
        form.add(etiqueta("Crear ticket y añadir primera línea"));
        form.add(fila(etiqueta("Referencia"), refTicket));
        form.add(etiqueta("id_estacion / id_empleado / id_cliente"));
        form.add(fila(idEstacion, idEmpleado, idCliente));
        form.add(etiqueta("id_producto / cantidad"));
        form.add(fila(idProductoLinea, cantLinea));
        form.add(etiqueta(""));
        form.add(boton("Crear ticket + línea", () -> {
            Integer cliente = texto(idCliente).isEmpty() ? null : entero(idCliente);
            int venta = Servicios.crearVenta(texto(refTicket), entero(idEstacion),
                    entero(idEmpleado), cliente);
            int linea = Servicios.anadirLineaVenta(venta,
                    entero(idProductoLinea), decimal(cantLinea));
            return "Ticket " + venta + " creado con línea " + linea
                    + "\n" + Servicios.resumenTicketProcedimiento(venta);
        }));
        form.add(etiqueta("Registrar pago (controla la suma)"));
        form.add(fila(etiqueta("id_venta / importe"), idVenta, importe));
        form.add(etiqueta("Medio / referencia"));
        form.add(fila(medio, refOperacion));
        form.add(etiqueta(""));
        form.add(boton("Registrar pago", () -> Servicios.registrarPago(
                entero(idVenta), decimal(importe), texto(medio).toUpperCase(),
                texto(refOperacion).isEmpty() ? null : texto(refOperacion))));
        form.add(etiqueta("Anular venta abierta sin pagos ni devoluciones"));
        form.add(boton("Anular venta", () -> Servicios.anularVenta(entero(idVenta))));

        p.add(new JScrollPane(form), BorderLayout.CENTER);
        return p;
    }

    // -------------------- PESTAÑA 3: DEVOLUCIONES --------------------

    private JPanel panelDevoluciones() {
        JPanel p = new JPanel(new BorderLayout(8, 8));
        p.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel form = new JPanel(new GridLayout(0, 2, 8, 8));
        JTextField apta = new JTextField("0", 4);

        form.add(etiqueta("id_linea_venta / id_empleado"));
        form.add(fila(idLinea, idEmpleado));
        form.add(etiqueta("Cantidad a devolver / motivo"));
        form.add(fila(cantidad, motivo));
        form.add(etiqueta("Apta para reventa (0 o 1)"));
        form.add(apta);
        form.add(etiqueta(""));
        form.add(boton("Registrar devolución", () -> Servicios.registrarDevolucion(
                entero(idLinea), entero(idEmpleado), decimal(cantidad),
                texto(motivo), "1".equals(texto(apta)))));
        form.add(etiqueta("Concurrencia"));
        form.add(boton("Simular dos devoluciones simultáneas (FOR UPDATE)", () ->
                        Servicios.demoDevolucionesSimultaneas()));

        p.add(new JScrollPane(form), BorderLayout.CENTER);
        return p;
    }

    // -------------------- PESTAÑA 4: GESTIÓN Y DEMOS --------------------

    private JPanel panelGestion() {
        JPanel p = new JPanel(new BorderLayout(8, 8));
        p.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel form = new JPanel(new GridLayout(0, 2, 8, 8));
        JTextField idSurtidor = new JTextField("2", 6);
        JTextField idAcuerdo = new JTextField("1", 6);
        JTextField idSupervisor = new JTextField("1", 6);
        JTextField codCampana = new JTextField("CAMP-SWING", 12);
        JTextField nomCampana = new JTextField("Campaña Swing", 16);
        JTextField fechaInicio = new JTextField("2026-09-01", 12);
        JTextField fechaFin = new JTextField("2026-09-30", 12);

        form.add(etiqueta("Baja del último surtidor / último acuerdo"));
        form.add(fila(idSurtidor, idAcuerdo));
        form.add(etiqueta(""));
        form.add(fila(
                boton("Baja surtidor", () -> Servicios.bajaSurtidor(entero(idSurtidor))),
                boton("Baja acuerdo", () -> Servicios.bajaAcuerdo(entero(idAcuerdo)))));
        form.add(etiqueta("Supervisión (evita ciclos)"));
        form.add(fila(etiqueta("id_empleado"), idEmpleado, etiqueta("id_supervisor"), idSupervisor));
        form.add(etiqueta(""));
        form.add(boton("Asignar supervisor", () -> Servicios.asignarSupervisor(
                entero(idEmpleado), entero(idSupervisor))));
        form.add(etiqueta("Campaña sin solapamiento"));
        form.add(fila(codCampana, nomCampana));
        form.add(etiqueta("Fecha inicio / fecha fin"));
        form.add(fila(fechaInicio, fechaFin));
        form.add(etiqueta(""));
        form.add(boton("Crear campaña", () -> Servicios.crearCampana(
                texto(codCampana), texto(nomCampana),
                LocalDate.parse(texto(fechaInicio)), LocalDate.parse(texto(fechaFin)))));
        form.add(etiqueta("Transacciones y listados"));
        form.add(fila(
                boton("Demo COMMIT y ROLLBACK", () ->
                        Servicios.demoTransaccionCommitYRollback()),
                boton("Listar tablas maestras", this::listarMaestras)));
        form.add(etiqueta("Volver al estado inicial"));
        form.add(boton("Preparar BD de pruebas (PrepararBD)", () -> {
            PrepararBD.preparar();
            return "Base de datos de pruebas reiniciada: "
                    + ConexionMySQL.nombreBaseDatos();
        }));

        p.add(new JScrollPane(form), BorderLayout.CENTER);
        return p;
    }

    private String listarMaestras() throws SQLException {
        StringBuilder sb = new StringBuilder();
        try (Connection c = ConexionMySQL.abrir()) {
            sb.append("Estaciones:\n").append(unir(GasolineraDAO.listarTexto(c,
                    GasolineraDAO.SQL_LISTAR_ESTACIONES))).append('\n');
            sb.append("Surtidores:\n").append(unir(GasolineraDAO.listarTexto(c,
                    GasolineraDAO.SQL_LISTAR_SURTIDORES))).append('\n');
            sb.append("Empleados:\n").append(unir(GasolineraDAO.listarTexto(c,
                    GasolineraDAO.SQL_LISTAR_EMPLEADOS))).append('\n');
            sb.append("Ventas:\n").append(unir(GasolineraDAO.listarTexto(c,
                    GasolineraDAO.SQL_LISTAR_VENTAS)));
        }
        return sb.toString();
    }

    // -------------------- AYUDAS DE INTERFAZ (sin lógica de negocio) --------------------

    @FunctionalInterface
    private interface Operacion {
        String ejecutar() throws Exception;
    }

    /** Ejecuta un servicio, escribe el resultado en la consola o muestra el rechazo. */
    private void ejecutar(Operacion operacion) {
        try {
            escribir(operacion.ejecutar());
        } catch (ReglaException e) {
            escribir("RECHAZADO: " + e.getMessage());
            JOptionPane.showMessageDialog(this, e.getMessage(),
                    "Regla de negocio", JOptionPane.WARNING_MESSAGE);
        } catch (Exception e) {
            escribir("ERROR: " + e.getMessage());
            JOptionPane.showMessageDialog(this, e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private JButton boton(String texto, Operacion operacion) {
        JButton b = new JButton(texto);
        b.addActionListener(e -> ejecutar(operacion));
        return b;
    }

    private JPanel fila(Object... componentes) {
        JPanel p = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 6, 2));
        for (Object o : componentes) {
            p.add(o instanceof String s ? etiqueta(s) : (java.awt.Component) o);
        }
        return p;
    }

    private JLabel etiqueta(String texto) {
        return new JLabel(texto);
    }

    private void escribir(String texto) {
        consola.append(texto + "\n\n");
        consola.setCaretPosition(consola.getDocument().getLength());
    }

    private String resultadoLista(List<Producto> productos) throws SQLException {
        return unir(productos);
    }

    private static String unir(List<?> lista) {
        if (lista.isEmpty()) {
            return "(sin resultados)";
        }
        StringBuilder sb = new StringBuilder();
        for (Object o : lista) {
            sb.append(o).append('\n');
        }
        return sb.toString().stripTrailing();
    }

    private static String texto(JTextField campo) {
        return campo.getText().trim();
    }

    private static int entero(JTextField campo) {
        return Integer.parseInt(texto(campo));
    }

    private static BigDecimal decimal(JTextField campo) {
        return new BigDecimal(texto(campo));
    }

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignorado) {
            // Si el sistema no tiene LookAndFeel propio se usa el de Swing.
        }
        SwingUtilities.invokeLater(() -> new VentanaGasolinera().setVisible(true));
    }
}
