package co.edu.unicauca.contratacionvri.estadisticas.fachadaServicios.DTORespuesta;

import java.time.LocalDate;

import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.EstadoContrato;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Contrato de un conteo por fecha: lo necesario para listarlo y enlazar a su expediente. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ContratoFechaDTORespuesta {

    private Long id;
    /** "6.1-17.13/023". */
    private String numero;
    private Integer anio;
    private EstadoContrato estado;
    private String objeto;
    /** Nombre completo del contratista, o nulo si aún no tiene. */
    private String contratista;
    /** La fecha contada (terminación pactada o terminación). */
    private LocalDate fecha;
}
