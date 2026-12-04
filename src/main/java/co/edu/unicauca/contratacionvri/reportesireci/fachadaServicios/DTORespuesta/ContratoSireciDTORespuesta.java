package co.edu.unicauca.contratacionvri.reportesireci.fachadaServicios.DTORespuesta;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Datos SIRECI del contrato. Si aún no se han guardado, observaciones vacías y 0 veces previas. */
@Getter
@Setter
@NoArgsConstructor
public class ContratoSireciDTORespuesta {

    private Long contratoId;
    private String numero;
    /** Columna AU del F5.2. */
    private String observacionesSireci;
    /** Veces que se reportó antes de existir el sistema. */
    private Integer vecesReportadoPrevias;
    /** Veces reportado en los periodos generados en el sistema. */
    private long vecesReportadoEnSistema;
}
