package gasolinera.modelo;

import java.math.BigDecimal;
import java.sql.Timestamp;

public class HistorialPrecio {
    // ATRIBUTOS
    private int id;
    private int idProducto;
    private BigDecimal precioAnterior;
    private BigDecimal precioNuevo;
    private Timestamp fechaCambio;

    // CONSTRUCTOR
    public HistorialPrecio(int id, int idProducto, BigDecimal precioAnterior,
                           BigDecimal precioNuevo, Timestamp fechaCambio) {
        this.id = id;
        this.idProducto = idProducto;
        this.precioAnterior = precioAnterior;
        this.precioNuevo = precioNuevo;
        this.fechaCambio = fechaCambio;
    }

    // GETTERS Y SETTERS
    public int getId() { return id; }
    public int getIdProducto() { return idProducto; }
    public BigDecimal getPrecioAnterior() { return precioAnterior; }
    public BigDecimal getPrecioNuevo() { return precioNuevo; }
    public Timestamp getFechaCambio() { return fechaCambio; }

    // STRING
    @Override
    public String toString() {
        return fechaCambio + " | producto " + idProducto + " | "
                + precioAnterior + " -> " + precioNuevo + " €";
    }
}
