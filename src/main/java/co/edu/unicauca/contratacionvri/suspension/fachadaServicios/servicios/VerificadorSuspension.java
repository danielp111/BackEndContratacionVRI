package co.edu.unicauca.contratacionvri.suspension.fachadaServicios.servicios;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.ContratoEntity;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.EstadoContrato;
import co.edu.unicauca.contratacionvri.excepciones.excepcionesPropias.ContratoSuspendidoException;
import co.edu.unicauca.contratacionvri.excepciones.excepcionesPropias.ReglaNegocioException;
import co.edu.unicauca.contratacionvri.suspension.accesoADatos.modelos.SuspensionContratoEntity;
import co.edu.unicauca.contratacionvri.suspension.accesoADatos.repositorios.SuspensionContratoRepositorio;
import co.edu.unicauca.contratacionvri.suspension.fachadaServicios.DTORespuesta.SuspensionDTORespuesta;
import lombok.RequiredArgsConstructor;

/**
 * Implementación de {@link IVerificadorSuspension}. Solo depende del repositorio de suspensiones, así
 * el soporte del detalle del contrato puede usarla sin crear un ciclo con SuspensionServicioImpl.
 */
@Service
@RequiredArgsConstructor
public class VerificadorSuspension implements IVerificadorSuspension {

    static final ZoneId ZONA = ZoneId.of("America/Bogota");

    private final SuspensionContratoRepositorio repositorio;

    static LocalDate hoy() {
        return LocalDate.now(ZONA);
    }

    @Override
    public void verificarNoSuspendido(ContratoEntity contrato) {
        sincronizar(contrato, hoy(), null);
        Optional<SuspensionContratoEntity> vigente = repositorio.buscarQueCubre(contrato.getId(), hoy());
        if (vigente.isPresent()) {
            SuspensionContratoEntity s = vigente.get();
            throw new ContratoSuspendidoException("El contrato " + contrato.getNumero() + " está suspendido del "
                    + s.getFechaInicio() + " al " + s.getFechaFin() + ": mientras tanto no se puede modificar "
                    + "(solo el otrosí y las suspensiones)");
        }
    }

    @Override
    public boolean sincronizar(ContratoEntity contrato, LocalDate fecha, EstadoContrato respaldo) {
        if (contrato.getId() == null || contrato.estaAnulado()) {
            return false;
        }
        Optional<SuspensionContratoEntity> vigente = repositorio.buscarQueCubre(contrato.getId(), fecha);
        if (vigente.isPresent()) {
            SuspensionContratoEntity s = vigente.get();
            if (!contrato.estaSuspendido()) {
                s.setEstadoAnterior(contrato.suspender());
                return true;
            }
            if (s.getEstadoAnterior() == null) {
                // Empalma con una suspensión anterior: hereda el estado al que debe volver el contrato.
                s.setEstadoAnterior(estadoAnterior(contrato, respaldo));
            }
            return false;
        }
        if (contrato.estaSuspendido()) {
            contrato.reanudar(estadoAnterior(contrato, respaldo));
            return true;
        }
        return false;
    }

    private EstadoContrato estadoAnterior(ContratoEntity contrato, EstadoContrato respaldo) {
        return repositorio.findFirstByContratoIdAndEstadoAnteriorIsNotNullOrderByFechaInicioDesc(contrato.getId())
                .map(SuspensionContratoEntity::getEstadoAnterior)
                .orElse(respaldo);
    }

    @Override
    public SuspensionDTORespuesta suspensionVigente(Long contratoId) {
        return repositorio.buscarQueCubre(contratoId, hoy()).map(VerificadorSuspension::aRespuesta).orElse(null);
    }

    @Override
    public void validarFechaFueraDeSuspension(ContratoEntity contrato, LocalDate fecha, String queEs) {
        if (fecha == null || contrato.getId() == null) {
            return;
        }
        repositorio.buscarQueCubre(contrato.getId(), fecha).ifPresent(s -> {
            throw new ReglaNegocioException("La fecha " + queEs + " (" + fecha + ") cae dentro de la suspensión del contrato "
                    + contrato.getNumero() + " (del " + s.getFechaInicio() + " al " + s.getFechaFin()
                    + "): durante la suspensión la ejecución está detenida");
        });
    }

    @Override
    public void validarTerminacion(ContratoEntity contrato) {
        LocalDate terminacion = contrato.getFechaTerminacion();
        if (terminacion == null || contrato.getId() == null) {
            return;
        }
        List<SuspensionContratoEntity> chocan = repositorio.buscarQueTerminanDesde(contrato.getId(), terminacion);
        if (!chocan.isEmpty()) {
            SuspensionContratoEntity s = chocan.get(0);
            throw new ReglaNegocioException("La fecha de terminación (" + terminacion + ") no puede caer dentro de una "
                    + "suspensión ni antes de que termine: el contrato " + contrato.getNumero() + " tiene una suspensión del "
                    + s.getFechaInicio() + " al " + s.getFechaFin() + ". Acorte o borre la suspensión primero");
        }
    }

    static SuspensionDTORespuesta aRespuesta(SuspensionContratoEntity s) {
        return new SuspensionDTORespuesta(s.getId(), s.getContrato().getId(), s.getFechaInicio(), s.getFechaFin(),
                ChronoUnit.DAYS.between(s.getFechaInicio(), s.getFechaFin()) + 1, s.getMotivo(), s.getEstadoAnterior(),
                s.cubre(hoy()), s.getCreadoEn(), s.getCreadoPor());
    }
}
