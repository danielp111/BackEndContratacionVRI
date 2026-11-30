package co.edu.unicauca.contratacionvri.seguridad;

import org.springframework.security.core.AuthenticationException;

/**
 * El token es válido pero la persona no puede entrar: no está registrada, está inactiva o su cuenta
 * de Google no coincide con la guardada. Se responde 403 (no 401): volver a iniciar sesión no lo arregla.
 */
public class UsuarioNoAutorizadoException extends AuthenticationException {

    public UsuarioNoAutorizadoException(String mensaje) {
        super(mensaje);
    }
}
