package co.edu.unicauca.contratacionvri.excepciones.excepcionesPropias;

import co.edu.unicauca.contratacionvri.excepciones.CodigoError;
import lombok.Getter;

/**
 * Se intenta modificar un contrato suspendido (sus datos, su detalle o sus pagos). Se responde con
 * HTTP 409: la petición es válida, pero choca con el estado actual del contrato.
 */
@Getter
public class ContratoSuspendidoException extends RuntimeException {

    private final CodigoError codigoError = CodigoError.CONTRATO_SUSPENDIDO;

    public ContratoSuspendidoException(String mensaje) {
        super(mensaje);
    }
}
