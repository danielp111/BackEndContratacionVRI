package co.edu.unicauca.contratacionvri.contrato.fachadaServicios.servicios;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

import org.springframework.stereotype.Component;

import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.ContratoEntity;
import co.edu.unicauca.contratacionvri.excepciones.excepcionesPropias.AccesoDenegadoException;
import co.edu.unicauca.contratacionvri.seguridad.UsuarioActual;
import co.edu.unicauca.contratacionvri.seguridad.UsuarioAutenticado;
import lombok.RequiredArgsConstructor;

/**
 * Un ABOGADO solo lista, lee y modifica sus contratos ({@code contrato.responsable_id}) y solo crea
 * contratos a su nombre. ADMIN y VICERRECTOR ven todos (lo que cada rol puede escribir lo decide
 * ConfiguracionSeguridad por ruta). Sin usuario autenticado (llamadas internas) no se restringe.
 */
@Component
@RequiredArgsConstructor
public class ControlAccesoContratos {

    private final UsuarioActual usuarioActual;

    /** 403 si el usuario es abogado y el contrato no es suyo. */
    public ContratoEntity verificar(ContratoEntity contrato) {
        abogado().ifPresent(abogadoId -> {
            if (!abogadoId.equals(contrato.getResponsable().getId())) {
                throw new AccesoDenegadoException("El contrato " + contrato.getNumero()
                        + " no está a su cargo: un abogado solo puede consultar y modificar sus contratos");
            }
        });
        return contrato;
    }

    /** 403 si un abogado intenta crear un contrato o pasarlo a nombre de otro abogado. */
    public void verificarResponsable(Long responsableId) {
        abogado().ifPresent(abogadoId -> {
            if (!abogadoId.equals(responsableId)) {
                throw new AccesoDenegadoException("Un abogado solo puede tener contratos a su nombre: el responsable debe ser"
                        + " su propio registro de abogado (id " + abogadoId + ")");
            }
        });
    }

    /**
     * 403 si un abogado cambia la fecha de terminación o la terminación pactada: las registra solo el
     * ADMIN. Reenviarlas sin cambios (el PUT es el formulario completo) sí se permite.
     */
    public void verificarFechasDeTerminacion(ContratoEntity actual, LocalDate terminacion, LocalDate terminacionPactada) {
        abogado().ifPresent(abogadoId -> {
            if (!Objects.equals(actual.getFechaTerminacion(), terminacion)
                    || !Objects.equals(actual.getFechaTerminacionPactada(), terminacionPactada)) {
                throw new AccesoDenegadoException("La fecha de terminación y la terminación pactada del contrato "
                        + actual.getNumero() + " solo las registra el administrador");
            }
        });
    }

    /**
     * El responsable por el que se filtra un listado: para un abogado, siempre él mismo (403 si pide los
     * de otro); para los demás, el pedido (o ninguno).
     */
    public Long responsableParaListado(Long pedido) {
        Optional<Long> propio = abogado();
        if (propio.isEmpty()) {
            return pedido;
        }
        if (pedido != null && !pedido.equals(propio.get())) {
            throw new AccesoDenegadoException("Un abogado solo puede listar sus propios contratos");
        }
        return propio.get();
    }

    /** El id del abogado si el usuario tiene rol ABOGADO; 403 si tiene el rol pero no sus datos de abogado. */
    private Optional<Long> abogado() {
        Optional<UsuarioAutenticado> usuario = usuarioActual.obtener().filter(UsuarioAutenticado::esAbogado);
        if (usuario.isEmpty()) {
            return Optional.empty();
        }
        if (usuario.get().abogadoId() == null) {
            throw new AccesoDenegadoException("El usuario " + usuario.get().correo()
                    + " tiene rol ABOGADO pero no tiene datos de abogado registrados; solicítelos al administrador");
        }
        return Optional.of(usuario.get().abogadoId());
    }
}
