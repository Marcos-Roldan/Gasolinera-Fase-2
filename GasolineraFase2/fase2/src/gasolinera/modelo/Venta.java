package gasolinera.modelo;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/** Venta con sus elementos relacionados (líneas y pagos) reconstruidos desde varias filas. */
public class Venta {
    // ATRIBUTOS
    private int id;
    private String referenciaTicket;
    private Timestamp fechaHora;
    private String estado;
    private int idEstacion;
    private int idEmpleado;
    private Integer idCliente;
    private List<LineaVenta> lineas = new ArrayList<>();
    private List<Pago> pagos = new ArrayList<>();

    // CONSTRUCTOR
    public Venta(int id, String referenciaTicket, Timestamp fechaHora, String estado,
                 int idEstacion, int idEmpleado, Integer idCliente) {
        this.id = id;
        this.referenciaTicket = referenciaTicket;
        this.fechaHora = fechaHora;
        this.estado = estado;
        this.idEstacion = idEstacion;
        this.idEmpleado = idEmpleado;
        this.idCliente = idCliente;
    }

    // GETTERS Y SETTERS
    public int getId() { return id; }
    public String getReferenciaTicket() { return referenciaTicket; }
    public Timestamp getFechaHora() { return fechaHora; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public int getIdEstacion() { return idEstacion; }
    public int getIdEmpleado() { return idEmpleado; }
    public Integer getIdCliente() { return idCliente; }
    public List<LineaVenta> getLineas() { return lineas; }
    public List<Pago> getPagos() { return pagos; }

    public BigDecimal totalLineas() {
        return lineas.stream().map(LineaVenta::getImporteLinea)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal totalPagado() {
        return pagos.stream().map(Pago::getImporte)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // STRING
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("Ticket ").append(referenciaTicket).append(" | estado: ").append(estado)
                .append(" | fecha: ").append(fechaHora).append('\n');
        for (LineaVenta l : lineas) sb.append(l).append('\n');
        for (Pago p : pagos) sb.append(p).append('\n');
        sb.append("  TOTAL líneas: ").append(totalLineas())
                .append(" € | TOTAL pagado: ").append(totalPagado()).append(" €");
        return sb.toString();
    }
}
