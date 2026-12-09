package co.edu.unicauca.contratacionvri.contrato.fachadaServicios.DTOPeticion;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Contrato o convenio firmado antes de existir el sistema, con su número original (POST
 * /api/contratos/migrados, solo ADMIN). Trae lo mismo que la creación normal y, además, uno de estos
 * dos (no ambos):
 * <ul>
 *   <li>{@code consecutivo}: el número original con el formato actual (serie del tipo + consecutivo);</li>
 *   <li>{@code numeroHeredado}: el número con un formato antiguo ("11 de 2015", "6.1-18.1/001-2024"),
 *       que se reporta tal cual en el SIRECI.</li>
 * </ul>
 */
@Getter
@Setter
@NoArgsConstructor
public class ContratoMigradoDTOPeticion extends ContratoDTOPeticion {

    @NotNull(message = "El tipo de contrato es obligatorio")
    @Positive(message = "El tipo de contrato debe ser un identificador válido")
    private Long tipoContratoId;

    @NotNull(message = "El año del contrato es obligatorio")
    @Min(value = 2000, message = "El año debe estar entre 2000 y 2100")
    @Max(value = 2100, message = "El año debe estar entre 2000 y 2100")
    private Integer anio;

    @Positive(message = "El consecutivo debe ser mayor que cero")
    @Max(value = 99999, message = "El consecutivo admite máximo 5 dígitos")
    private Integer consecutivo;

    @Size(max = 60, message = "El número heredado admite máximo 60 caracteres")
    private String numeroHeredado;
}
