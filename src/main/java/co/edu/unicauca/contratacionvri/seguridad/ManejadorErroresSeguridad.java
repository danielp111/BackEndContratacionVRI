package co.edu.unicauca.contratacionvri.seguridad;

import java.io.IOException;
import java.time.LocalDateTime;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;

import co.edu.unicauca.contratacionvri.excepciones.CodigoError;
import co.edu.unicauca.contratacionvri.excepciones.ErrorRespuesta;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

/**
 * Errores de seguridad con el mismo {@link ErrorRespuesta} que el resto de la API. Ocurren en los
 * filtros, antes de llegar a los controladores, por eso no los atiende ControladorExcepciones.
 * <ul>
 * <li>401: sin token, token vencido o inválido (incluye dominio distinto de la universidad).</li>
 * <li>403: token válido pero el usuario no está registrado o está inactivo, o su rol no permite la operación.</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class ManejadorErroresSeguridad implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final ObjectMapper json;

    @Override
    public void commence(HttpServletRequest req, HttpServletResponse res, AuthenticationException ex) throws IOException {
        if (ex instanceof UsuarioNoAutorizadoException) {
            escribir(req, res, HttpStatus.FORBIDDEN, CodigoError.ACCESO_DENEGADO, ex.getMessage());
        } else if (ex instanceof InvalidBearerTokenException) {
            escribir(req, res, HttpStatus.UNAUTHORIZED, CodigoError.NO_AUTENTICADO, motivoTokenInvalido(ex));
        } else {
            escribir(req, res, HttpStatus.UNAUTHORIZED, CodigoError.NO_AUTENTICADO,
                    "Debe iniciar sesión con su cuenta institucional y enviar el token en Authorization: Bearer");
        }
    }

    @Override
    public void handle(HttpServletRequest req, HttpServletResponse res, AccessDeniedException ex) throws IOException {
        escribir(req, res, HttpStatus.FORBIDDEN, CodigoError.ACCESO_DENEGADO, "Su rol no permite " + req.getMethod()
                + " " + req.getRequestURI());
    }

    /** Los mensajes de ValidadorTokenUnicauca van en español; los de Spring (vencido, firma) se traducen. */
    private static String motivoTokenInvalido(AuthenticationException ex) {
        if (ex.getCause() instanceof JwtValidationException validacion) {
            for (OAuth2Error error : validacion.getErrors()) {
                String descripcion = error.getDescription();
                if (descripcion != null && descripcion.startsWith("Jwt expired")) {
                    return "El token venció; inicie sesión de nuevo";
                }
                if (descripcion != null && !descripcion.isBlank()) {
                    return descripcion;
                }
            }
        }
        return "El token no es válido; inicie sesión de nuevo";
    }

    private void escribir(HttpServletRequest req, HttpServletResponse res, HttpStatus estado, CodigoError codigo,
                          String mensaje) throws IOException {
        ErrorRespuesta cuerpo = ErrorRespuesta.builder()
                .codigoError(codigo.getCodigo())
                .mensaje(mensaje)
                .codigoHttp(estado.value())
                .url(req.getRequestURL().toString())
                .metodo(req.getMethod())
                .fecha(LocalDateTime.now())
                .build();
        res.setStatus(estado.value());
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.setCharacterEncoding("UTF-8");
        if (estado == HttpStatus.UNAUTHORIZED) {
            res.setHeader("WWW-Authenticate", "Bearer");
        }
        json.writeValue(res.getOutputStream(), cuerpo);
    }
}
