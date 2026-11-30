package co.edu.unicauca.contratacionvri.seguridad;

import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.util.Set;

import javax.crypto.spec.SecretKeySpec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jwt.JWTParser;

/**
 * Decodificador de los tokens que llegan en {@code Authorization: Bearer}.
 *
 * <ul>
 * <li><b>Google</b> (siempre): token de identidad firmado con RS256; la firma se valida con las claves
 * públicas de Google, que se descargan la primera vez y se guardan en caché. No hace falta el client secret.</li>
 * <li><b>Locales</b> (solo si {@code vri.auth.tokens-locales.clave} tiene valor, es decir, en desarrollo y
 * pruebas): tokens HS256 con emisor {@value #EMISOR_LOCAL} firmados con esa clave, para Postman y las
 * pruebas sin pasar por Google. Pasan las mismas reglas de audiencia, dominio y correo verificado.
 * En producción la propiedad va vacía.</li>
 * </ul>
 */
@Configuration
public class ConfiguracionTokens {

    /** Emisor de los tokens locales (herramientas/token-local.py). */
    public static final String EMISOR_LOCAL = "vri-local";
    private static final String CLAVES_GOOGLE = "https://www.googleapis.com/oauth2/v3/certs";
    private static final Set<String> EMISORES_GOOGLE = Set.of("accounts.google.com", "https://accounts.google.com");
    private static final int LONGITUD_MINIMA_CLAVE = 32;

    private static final Logger log = LoggerFactory.getLogger(ConfiguracionTokens.class);

    @Bean
    public JwtDecoder decodificadorTokens(@Value("${vri.auth.google.client-id}") String clientId,
                                          @Value("${vri.auth.dominio}") String dominio,
                                          @Value("${vri.auth.tokens-locales.clave:}") String claveLocal) {
        NimbusJwtDecoder google = NimbusJwtDecoder.withJwkSetUri(CLAVES_GOOGLE).build();
        google.setJwtValidator(new DelegatingOAuth2TokenValidator<>(new JwtTimestampValidator(),
                new ValidadorTokenUnicauca(EMISORES_GOOGLE, clientId, dominio)));
        if (claveLocal == null || claveLocal.isBlank()) {
            return google;
        }

        byte[] bytes = claveLocal.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < LONGITUD_MINIMA_CLAVE) {
            throw new IllegalStateException("vri.auth.tokens-locales.clave debe tener al menos " + LONGITUD_MINIMA_CLAVE + " caracteres");
        }
        NimbusJwtDecoder local = NimbusJwtDecoder.withSecretKey(new SecretKeySpec(bytes, "HmacSHA256"))
                .macAlgorithm(MacAlgorithm.HS256).build();
        local.setJwtValidator(new DelegatingOAuth2TokenValidator<>(new JwtTimestampValidator(),
                new ValidadorTokenUnicauca(Set.of(EMISOR_LOCAL), clientId, dominio)));
        log.warn("Tokens locales HABILITADOS (vri.auth.tokens-locales.clave): solo para desarrollo y pruebas, nunca en producción");

        return token -> esHs256(token) ? local.decode(token) : google.decode(token);
    }

    private static boolean esHs256(String token) {
        try {
            return JWSAlgorithm.HS256.equals(JWTParser.parse(token).getHeader().getAlgorithm());
        } catch (ParseException e) {
            throw new BadJwtException("El token no tiene el formato de un JWT", e);
        }
    }
}
