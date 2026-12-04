package co.edu.unicauca.contratacionvri.reportesireci.fachadaServicios.DTORespuesta;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Un periodo (año y mes) del reporte SIRECI ya generado. Al generar trae además las {@code advertencias}
 * (no impiden generar); al consultar el periodo trae las {@code filas}.
 */
@Getter
@Setter
@NoArgsConstructor
public class PeriodoSireciDTORespuesta {

    private Integer anio;
    private Integer mes;
    /** Último día del mes: los avances programados se calculan a esta fecha. */
    private LocalDate fechaCorte;
    private LocalDateTime fechaGeneracion;
    private long contratos;
    private List<String> advertencias;
    private List<FilaSireciDTORespuesta> filas;
}
