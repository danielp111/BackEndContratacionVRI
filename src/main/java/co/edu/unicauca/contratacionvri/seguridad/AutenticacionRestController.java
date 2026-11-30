package co.edu.unicauca.contratacionvri.seguridad;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * El frontend lo llama justo después del inicio de sesión con Google para saber quién es el usuario,
 * su rol (qué menús mostrar) y su abogado (para filtrar sus contratos). 403 si no está registrado o
 * está inactivo.
 */
@RestController
@RequestMapping("/api/auth")
public class AutenticacionRestController {

    @GetMapping("/yo")
    public ResponseEntity<UsuarioAutenticado> yo(@AuthenticationPrincipal UsuarioAutenticado usuario) {
        return ResponseEntity.ok(usuario);
    }
}
