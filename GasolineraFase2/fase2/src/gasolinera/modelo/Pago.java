package gasolinera.modelo;

import java.math.BigDecimal;
import java.sql.Timestamp;

public class Pago {
    // ATRIBUTOS
    private int id;
    private int idVenta;
    private Timestamp fechaHora;
    private BigDecimal importe;
    private String medioPago;
    private String referenciaOperacion;

    // CONSTRUCTOR
    public Pago(int id, int idVenta, Timestamp fechaHora, BigDecimal importe,
                String medioPago, String referenciaOperacion) {
        this.id = id;
        this.idVenta = idVenta;
        this.fechaHora = fechaHora;
        this.importe = importe;
        this.medioPago = medioPago;
        this.referenciaOperacion = referenciaOperacion;
    }

    // GETTERS Y SETTERS
    public int getId() { return id; }
    public int getIdVenta() { return idVenta; }
    public Timestamp getFechaHora() { return fechaHora; }
    public BigDecimal getImporte() { return importe; }
    public String getMedioPago() { return medioPago; }
    public String getReferenciaOperacion() { return referenciaOperacion; }

    // STRING
    @Override
    public String toString() {
        return "  Pago: " + importe + " € (" + medioPago + ")";
    }
}
