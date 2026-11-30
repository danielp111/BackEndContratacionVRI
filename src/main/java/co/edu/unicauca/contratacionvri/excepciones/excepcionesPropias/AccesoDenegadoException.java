package co.edu.unicauca.contratacionvri.excepciones.excepcionesPropias;

import co.edu.unicauca.contratacionvri.excepciones.CodigoError;
import lombok.Getter;

/**
 * El usuario está autenticado pero no puede hacer esto con este registro (p. ej. un abogado con un
 * contrato que no es suyo). Se responde con HTTP 403.
 */
@Getter
public class AccesoDenegadoException extends RuntimeException {

    private final CodigoError codigoError = CodigoError.ACCESO_DENEGADO;

    public AccesoDenegadoException(String mensaje) {
        super(mensaje);
    }
}
