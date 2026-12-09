package co.edu.unicauca.contratacionvri.estadisticas.fachadaServicios.DTORespuesta;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Contratos (sin los anulados) por proyecto: solo los proyectos que tienen contratos, de más a menos. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ConteoPorProyectoDTORespuesta {

    /** Vigencia filtrada, o nulo si son todos los años. */
    private Integer anio;
    private long totalContratos;
    /** Contratos que aún no tienen proyecto. */
    private long sinProyecto;
    private List<ConteoDTORespuesta> proyectos;
}
