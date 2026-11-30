package co.edu.unicauca.contratacionvri.seguridad;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

/** Convierte el token ya validado en el usuario del sistema, con su rol y su abogado. Corre en cada petición. */
@Component
@RequiredArgsConstructor
public class ConvertidorTokenUsuario implements Converter<Jwt, AbstractAuthenticationToken> {

    private final ServicioAutenticacion servicio;

    @Override
    public AbstractAuthenticationToken convert(Jwt token) {
        boolean local = ConfiguracionTokens.EMISOR_LOCAL.equals(token.getClaimAsString("iss"));
        String googleId = local ? null : token.getSubject();
        UsuarioAutenticado usuario = servicio.resolver(googleId, token.getClaimAsString("email"));
        return new AutenticacionUsuario(usuario, token);
    }
}
