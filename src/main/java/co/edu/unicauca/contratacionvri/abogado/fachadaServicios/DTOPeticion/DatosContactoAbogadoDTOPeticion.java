package co.edu.unicauca.contratacionvri.abogado.fachadaServicios.DTOPeticion;

import co.edu.unicauca.contratacionvri.comun.utilidades.Textos;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Lo que el propio abogado cambia de su ficha ({@code PUT /api/abogados/yo}): sus datos de contacto.
 * Lo demás (nombre, documento, cargo, vinculación, dependencia, estado) es del ADMIN. Formulario
 * completo: lo que no se envía queda vacío. Mismas reglas que en {@link AbogadoDTOPeticion}.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DatosContactoAbogadoDTOPeticion {

    @Size(max = 120, message = "El correo institucional admite máximo 120 caracteres")
    @Email(message = "El correo institucional no tiene un formato válido")
    @Pattern(regexp = Textos.PATRON_CORREO_UNICAUCA, message = "El correo institucional " + Textos.MENSAJE_CORREO_UNICAUCA)
    private String correoInstitucional;

    @Size(max = 20, message = "El teléfono admite máximo 20 caracteres")
    @Pattern(regexp = "^[0-9+()\\s-]*$", message = "El teléfono solo admite números, espacios y los signos + - ( )")
    private String telefono;

    @Size(max = 40, message = "La tarjeta profesional admite máximo 40 caracteres")
    private String tarjetaProfesional;
}
