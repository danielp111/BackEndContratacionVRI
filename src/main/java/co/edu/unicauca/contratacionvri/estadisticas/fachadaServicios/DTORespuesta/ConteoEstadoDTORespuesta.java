package co.edu.unicauca.contratacionvri.estadisticas.fachadaServicios.DTORespuesta;

import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.EstadoContrato;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ConteoEstadoDTORespuesta {

    private EstadoContrato estado;
    private long cantidad;
}
