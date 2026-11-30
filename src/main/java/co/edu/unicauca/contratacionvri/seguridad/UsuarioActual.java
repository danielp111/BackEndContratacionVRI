package co.edu.unicauca.contratacionvri.seguridad;

import java.util.Optional;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import co.edu.unicauca.contratacionvri.usuario.accesoADatos.modelos.UsuarioEntity;
import co.edu.unicauca.contratacionvri.usuario.accesoADatos.repositorios.UsuarioRepositorio;
import lombok.RequiredArgsConstructor;

/**
 * Usuario de la petición en curso. Vacío fuera de una petición HTTP (carga inicial, tareas internas,
 * pruebas que llaman servicios directamente): por HTTP toda petición a /api/** llega autenticada.
 */
@Component
@RequiredArgsConstructor
public class UsuarioActual {

    private final UsuarioRepositorio usuarioRepositorio;

    public Optional<UsuarioAutenticado> obtener() {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacion != null && autenticacion.getPrincipal() instanceof UsuarioAutenticado usuario) {
            return Optional.of(usuario);
        }
        return Optional.empty();
    }

    public Optional<Long> id() {
        return obtener().map(UsuarioAutenticado::id);
    }

    /** Referencia al usuario para guardarla en una relación (autor, registrado por...), o null si no hay. */
    public UsuarioEntity referencia() {
        return id().map(usuarioRepositorio::getReferenceById).orElse(null);
    }
}
