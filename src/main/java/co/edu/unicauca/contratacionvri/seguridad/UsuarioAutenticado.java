package co.edu.unicauca.contratacionvri.seguridad;

import co.edu.unicauca.contratacionvri.usuario.accesoADatos.modelos.Rol;

/**
 * Usuario de la petición en curso, armado en cada petición a partir del token (ver
 * {@link ConvertidorTokenUsuario}). {@code abogadoId} solo existe si el usuario tiene datos de abogado.
 */
public record UsuarioAutenticado(Long id, String correo, String nombre, Rol rol, Long abogadoId) {

    public boolean esAdmin() {
        return rol == Rol.ADMIN;
    }

    public boolean esAbogado() {
        return rol == Rol.ABOGADO;
    }
}
