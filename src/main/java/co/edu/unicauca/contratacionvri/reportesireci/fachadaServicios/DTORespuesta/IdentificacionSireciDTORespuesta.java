package co.edu.unicauca.contratacionvri.reportesireci.fachadaServicios.DTORespuesta;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Contratista, interventor o supervisor en el formulario F5.2. */
@Getter
@Setter
@NoArgsConstructor
public class IdentificacionSireciDTORespuesta {

    private String tipoIdentificacion;
    private String cedulaRut;
    private String nit;
    private String dv;
    /** "2 DV 1". */
    private String dvTexto;
    private String cedulaExtranjeria;
    private String nombre;
}
