package gasolinera.modelo;

import java.math.BigDecimal;

public class LineaVenta {
    // ATRIBUTOS
    private int id;
    private int idVenta;
    private int numeroOrden;
    private int idProducto;
    private String descripcionProducto;
    private BigDecimal cantidad;
    private BigDecimal precioUnitarioAplicado;
    private BigDecimal importeLinea;

    // CONSTRUCTOR
    public LineaVenta(int id, int idVenta, int numeroOrden, int idProducto,
                      String descripcionProducto, BigDecimal cantidad,
                      BigDecimal precioUnitarioAplicado, BigDecimal importeLinea) {
        this.id = id;
        this.idVenta = idVenta;
        this.numeroOrden = numeroOrden;
        this.idProducto = idProducto;
        this.descripcionProducto = descripcionProducto;
        this.cantidad = cantidad;
        this.precioUnitarioAplicado = precioUnitarioAplicado;
        this.importeLinea = importeLinea;
    }

    // GETTERS Y SETTERS
    public int getId() { return id; }
    public int getIdVenta() { return idVenta; }
    public int getNumeroOrden() { return numeroOrden; }
    public int getIdProducto() { return idProducto; }
    public String getDescripcionProducto() { return descripcionProducto; }
    public BigDecimal getCantidad() { return cantidad; }
    public BigDecimal getPrecioUnitarioAplicado() { return precioUnitarioAplicado; }
    public BigDecimal getImporteLinea() { return importeLinea; }

    // STRING
    @Override
    public String toString() {
        return "  Línea " + numeroOrden + ": " + descripcionProducto + " × " + cantidad
                + " @ " + precioUnitarioAplicado + " = " + importeLinea + " €";
    }
}
