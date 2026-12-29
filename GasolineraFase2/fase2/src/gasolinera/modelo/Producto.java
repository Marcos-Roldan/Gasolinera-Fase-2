package gasolinera.modelo;

import java.math.BigDecimal;

public class Producto {
    // ATRIBUTOS
    private int id;
    private String referenciaComercial;
    private String descripcion;
    private BigDecimal precioVenta;
    private String estado;
    private String modalidad;
    private String formatoEnvase;
    private BigDecimal precisionPesada;

    // CONSTRUCTOR
    public Producto(int id, String referenciaComercial, String descripcion, BigDecimal precioVenta,
                    String estado, String modalidad, String formatoEnvase, BigDecimal precisionPesada) {
        this.id = id;
        this.referenciaComercial = referenciaComercial;
        this.descripcion = descripcion;
        this.precioVenta = precioVenta;
        this.estado = estado;
        this.modalidad = modalidad;
        this.formatoEnvase = formatoEnvase;
        this.precisionPesada = precisionPesada;
    }

    // GETTERS Y SETTERS
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getReferenciaComercial() { return referenciaComercial; }
    public void setReferenciaComercial(String referenciaComercial) { this.referenciaComercial = referenciaComercial; }
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
    public BigDecimal getPrecioVenta() { return precioVenta; }
    public void setPrecioVenta(BigDecimal precioVenta) { this.precioVenta = precioVenta; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public String getModalidad() { return modalidad; }
    public void setModalidad(String modalidad) { this.modalidad = modalidad; }
    public String getFormatoEnvase() { return formatoEnvase; }
    public void setFormatoEnvase(String formatoEnvase) { this.formatoEnvase = formatoEnvase; }
    public BigDecimal getPrecisionPesada() { return precisionPesada; }
    public void setPrecisionPesada(BigDecimal precisionPesada) { this.precisionPesada = precisionPesada; }

    // STRING
    @Override
    public String toString() {
        return id + " | " + referenciaComercial + " | " + descripcion + " | "
                + precioVenta + " € | " + estado + " | " + modalidad;
    }
}
