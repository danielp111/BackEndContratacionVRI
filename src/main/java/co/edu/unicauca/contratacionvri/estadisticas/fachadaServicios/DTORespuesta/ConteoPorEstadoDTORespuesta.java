package co.edu.unicauca.contratacionvri.estadisticas.fachadaServicios.DTORespuesta;

import java.time.LocalDate;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Contratos suscritos en un rango de fechas, por estado: los seis estados de un contrato vivo o
 * cerrado, también con 0. ANULADO no aparece: solo se anula un contrato en trámite.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ConteoPorEstadoDTORespuesta {

    private LocalDate suscripcionDesde;
    private LocalDate suscripcionHasta;
    private long total;
    private List<ConteoEstadoDTORespuesta> estados;
}
