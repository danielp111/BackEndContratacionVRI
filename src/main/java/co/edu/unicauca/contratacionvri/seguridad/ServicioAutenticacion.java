package co.edu.unicauca.contratacionvri.seguridad;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.edu.unicauca.contratacionvri.abogado.accesoADatos.repositorios.AbogadoRepositorio;
import co.edu.unicauca.contratacionvri.comun.utilidades.Textos;
import co.edu.unicauca.contratacionvri.usuario.accesoADatos.modelos.UsuarioEntity;
import co.edu.unicauca.contratacionvri.usuario.accesoADatos.repositorios.UsuarioRepositorio;
import lombok.RequiredArgsConstructor;

/**
 * Busca el usuario del sistema que corresponde a un token ya validado. Google solo confirma la
 * identidad: los usuarios los crea un ADMIN y no se auto-registran.
 */
@Service
@RequiredArgsConstructor
public class ServicioAutenticacion {

    private final UsuarioRepositorio usuarioRepositorio;
    private final AbogadoRepositorio abogadoRepositorio;

    /**
     * Con un token de Google busca por {@code google_id} (el "sub" del token) y, en el primer ingreso,
     * por correo, y entonces guarda el {@code google_id}. Con un token local (solo en desarrollo) busca
     * únicamente por correo y no toca el {@code google_id}.
     *
     * @param googleId el "sub" del token de Google, o {@code null} si el token es local
     */
    @Transactional
    public UsuarioAutenticado resolver(String googleId, String correo) {
        String correoLimpio = Textos.limpiarCorreo(correo);
        UsuarioEntity usuario = googleId == null ? null : usuarioRepositorio.findByGoogleId(googleId).orElse(null);
        if (usuario == null) {
            usuario = usuarioRepositorio.findByCorreo(correoLimpio).orElseThrow(() -> new UsuarioNoAutorizadoException(
                    "El correo " + correoLimpio + " no está registrado en el sistema; solicite el acceso al administrador"));
            if (googleId != null) {
                if (usuario.getGoogleId() != null) {
                    // El correo ya está vinculado a otra cuenta de Google: no se reemplaza en silencio.
                    throw new UsuarioNoAutorizadoException("La cuenta de Google de " + correoLimpio
                            + " no coincide con la registrada; comuníquese con el administrador");
                }
                usuario.setGoogleId(googleId);
                usuarioRepositorio.save(usuario);
            }
        }
        if (!Boolean.TRUE.equals(usuario.getActivo())) {
            throw new UsuarioNoAutorizadoException("El usuario " + usuario.getCorreo() + " está inactivo");
        }
        Long abogadoId = abogadoRepositorio.buscarIdPorUsuario(usuario.getId()).orElse(null);
        return new UsuarioAutenticado(usuario.getId(), usuario.getCorreo(), usuario.getNombre(), usuario.getRol(), abogadoId);
    }
}
