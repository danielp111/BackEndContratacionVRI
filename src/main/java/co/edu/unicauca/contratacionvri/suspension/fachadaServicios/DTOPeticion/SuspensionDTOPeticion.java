package co.edu.unicauca.contratacionvri.suspension.fachadaServicios.DTOPeticion;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Periodo de suspensión del contrato: ambas fechas incluidas. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SuspensionDTOPeticion {

    @NotNull(message = "La fecha de inicio de la suspensión es obligatoria")
    private LocalDate fechaInicio;

    @NotNull(message = "La fecha de fin de la suspensión es obligatoria")
    private LocalDate fechaFin;

    @Size(max = 390, message = "El motivo admite máximo 390 caracteres")
    private String motivo;
}
