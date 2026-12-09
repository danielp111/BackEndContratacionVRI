package co.edu.unicauca.contratacionvri.estadisticas.fachadaServicios.DTORespuesta;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Cantidad de contratos de una fuente de financiación o de un proyecto. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ConteoDTORespuesta {

    /** Id del ítem de catálogo o código del proyecto. */
    private Long id;
    private String nombre;
    private long cantidad;
}
