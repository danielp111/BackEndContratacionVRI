package co.edu.unicauca.contratacionvri.reportesireci.fachadaServicios.DTOPeticion;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Datos SIRECI del contrato (formulario completo: lo que no se envía queda vacío o en 0). */
@Getter
@Setter
@NoArgsConstructor
public class ContratoSireciDTOPeticion {

    @Size(max = 390, message = "Las observaciones para el SIRECI admiten máximo 390 caracteres")
    private String observacionesSireci;

    @PositiveOrZero(message = "Las veces reportado antes del sistema no pueden ser negativas")
    @Max(value = 9999, message = "Las veces reportado antes del sistema admiten máximo 9999")
    private Integer vecesReportadoPrevias;
}
