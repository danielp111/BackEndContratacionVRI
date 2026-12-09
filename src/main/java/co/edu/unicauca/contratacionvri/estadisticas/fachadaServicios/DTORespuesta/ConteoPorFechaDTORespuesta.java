package co.edu.unicauca.contratacionvri.estadisticas.fachadaServicios.DTORespuesta;

import java.time.LocalDate;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Contratos con una fecha (terminación pactada o terminación) dentro del rango, ambos extremos
 * incluidos: la cantidad y los contratos, ordenados por esa fecha.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ConteoPorFechaDTORespuesta {

    private LocalDate desde;
    private LocalDate hasta;
    private long cantidad;
    private List<ContratoFechaDTORespuesta> contratos;
}
