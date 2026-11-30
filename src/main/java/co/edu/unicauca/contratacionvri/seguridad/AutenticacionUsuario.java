package co.edu.unicauca.contratacionvri.seguridad;

import java.util.List;

import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

/** Autenticación de Spring Security con el usuario del sistema como principal y el rol como ROLE_x. */
public class AutenticacionUsuario extends AbstractAuthenticationToken {

    private final UsuarioAutenticado usuario;
    private final transient Jwt token;

    public AutenticacionUsuario(UsuarioAutenticado usuario, Jwt token) {
        super(List.of(new SimpleGrantedAuthority("ROLE_" + usuario.rol().name())));
        this.usuario = usuario;
        this.token = token;
        setAuthenticated(true);
    }

    @Override
    public UsuarioAutenticado getPrincipal() {
        return usuario;
    }

    @Override
    public Jwt getCredentials() {
        return token;
    }

    @Override
    public String getName() {
        return usuario.correo();
    }
}
