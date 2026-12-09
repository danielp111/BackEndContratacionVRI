package co.edu.unicauca.contratacionvri.estadisticas.fachadaServicios.DTORespuesta;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Contratos (sin los anulados) por fuente de financiación: todas las fuentes del catálogo, también con 0. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ConteoPorFuenteDTORespuesta {

    /** Vigencia filtrada, o nulo si son todos los años. */
    private Integer anio;
    private long totalContratos;
    /** Contratos que aún no tienen fuente de financiación. */
    private long sinFuente;
    private List<ConteoDTORespuesta> fuentes;
}
