package co.edu.unicauca.contratacionvri.excepciones.excepcionesPropias;

import co.edu.unicauca.contratacionvri.excepciones.CodigoError;
import lombok.Getter;

/**
 * Se viola una regla de negocio (obligatoriedad condicional, límites, orden de fechas...).
 * Se responde con HTTP 400. Si la regla es de un campo del formulario, {@link #campo} lo nombra y la
 * respuesta trae el mensaje también en {@code errores.<campo>}, para mostrarlo junto al campo.
 */
@Getter
public class ReglaNegocioException extends RuntimeException {

    private final CodigoError codigoError = CodigoError.VIOLACION_REGLA_DE_NEGOCIO;

    /** Campo del formulario al que se refiere la regla (nombre del DTO, p. ej. "numeroPagos"); null si no aplica. */
    private final String campo;

    public ReglaNegocioException(String mensaje) {
        this(mensaje, null);
    }

    public ReglaNegocioException(String mensaje, String campo) {
        super(mensaje);
        this.campo = campo;
    }
}
