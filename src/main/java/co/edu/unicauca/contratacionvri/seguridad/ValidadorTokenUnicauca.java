package co.edu.unicauca.contratacionvri.seguridad;

import java.util.Locale;
import java.util.Set;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Reglas propias sobre el token de identidad, además de la firma y la vigencia: emisor esperado,
 * audiencia = el ID de cliente del sistema, correo verificado y del dominio de la universidad tanto
 * en el claim {@code hd} (cuenta de Google Workspace) como en el {@code email}.
 */
public class ValidadorTokenUnicauca implements OAuth2TokenValidator<Jwt> {

    private final Set<String> emisores;
    private final String clientId;
    private final String dominio;

    public ValidadorTokenUnicauca(Set<String> emisores, String clientId, String dominio) {
        this.emisores = emisores;
        this.clientId = clientId;
        this.dominio = dominio.toLowerCase(Locale.ROOT);
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt token) {
        String emisor = token.getClaimAsString("iss");
        if (emisor == null || !emisores.contains(emisor)) {
            return error("El token no fue emitido por Google");
        }
        if (token.getAudience() == null || !token.getAudience().contains(clientId)) {
            return error("El token no fue emitido para este sistema");
        }
        if (!Boolean.TRUE.equals(token.getClaimAsBoolean("email_verified"))) {
            return error("El correo de la cuenta de Google no está verificado");
        }
        String hd = token.getClaimAsString("hd");
        String correo = token.getClaimAsString("email");
        if (hd == null || !hd.equalsIgnoreCase(dominio)
                || correo == null || !correo.toLowerCase(Locale.ROOT).endsWith("@" + dominio)) {
            return error("Solo se aceptan cuentas institucionales @" + dominio);
        }
        return OAuth2TokenValidatorResult.success();
    }

    private static OAuth2TokenValidatorResult error(String mensaje) {
        return OAuth2TokenValidatorResult.failure(new OAuth2Error(OAuth2ErrorCodes.INVALID_TOKEN, mensaje, null));
    }
}
