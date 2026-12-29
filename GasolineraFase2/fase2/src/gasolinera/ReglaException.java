package gasolinera;

/** Excepción de regla de negocio: el mensaje se muestra tal cual al usuario del menú. */
public class ReglaException extends RuntimeException {
    public ReglaException(String mensaje) {
        super(mensaje);
    }
}
