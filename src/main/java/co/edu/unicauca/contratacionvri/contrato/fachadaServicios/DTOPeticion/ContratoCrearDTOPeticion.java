package co.edu.unicauca.contratacionvri.contrato.fachadaServicios.DTOPeticion;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Null;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Crear el contrato y obtener su número. Basta con tipo, año, responsable y objeto; el resto de
 * los datos es opcional y se puede completar después.
 */
@Getter
@Setter
@NoArgsConstructor
public class ContratoCrearDTOPeticion extends ContratoDTOPeticion {

    @NotNull(message = "El tipo de contrato es obligatorio")
    @Positive(message = "El tipo de contrato debe ser un identificador válido")
    private Long tipoContratoId;

    @NotNull(message = "El año del contrato es obligatorio")
    private Integer anio;

    /** No se recibe: el número lo asigna el sistema. Solo los contratos migrados traen su número. */
    @Null(message = "El número heredado solo se registra en contratos migrados (POST /api/contratos/migrados)")
    private String numeroHeredado;

    /** No se recibe: el consecutivo lo asigna el sistema. */
    @Null(message = "El consecutivo lo asigna el sistema; un número original solo se registra en contratos migrados")
    private Integer consecutivo;
}
