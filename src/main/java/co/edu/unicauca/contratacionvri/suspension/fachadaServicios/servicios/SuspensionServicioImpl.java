package co.edu.unicauca.contratacionvri.suspension.fachadaServicios.servicios;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.edu.unicauca.contratacionvri.comun.utilidades.Textos;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.ContratoEntity;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.EstadoContrato;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.PagoEntity;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.repositorios.ContratoRepositorio;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.repositorios.PagoRepositorio;
import co.edu.unicauca.contratacionvri.contrato.fachadaServicios.servicios.ContratoDetalleSoporte;
import co.edu.unicauca.contratacionvri.excepciones.excepcionesPropias.EntidadNoExisteException;
import co.edu.unicauca.contratacionvri.excepciones.excepcionesPropias.EntidadYaExisteException;
import co.edu.unicauca.contratacionvri.excepciones.excepcionesPropias.ReglaNegocioException;
import co.edu.unicauca.contratacionvri.suspension.accesoADatos.modelos.SuspensionContratoEntity;
import co.edu.unicauca.contratacionvri.suspension.accesoADatos.repositorios.SuspensionContratoRepositorio;
import co.edu.unicauca.contratacionvri.suspension.fachadaServicios.DTOPeticion.SuspensionDTOPeticion;
import co.edu.unicauca.contratacionvri.suspension.fachadaServicios.DTORespuesta.SuspensionDTORespuesta;
import lombok.RequiredArgsConstructor;

/**
 * Suspensiones del contrato. Cada cambio bloquea la fila del contrato (como los pagos), así una
 * suspensión no se cruza con otra ni con un pago registrado al mismo tiempo. Se admiten con el
 * contrato suspendido, para corregirlas o terminarlas antes.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SuspensionServicioImpl implements ISuspensionServicio {

    private final SuspensionContratoRepositorio repositorio;
    private final ContratoRepositorio contratoRepositorio;
    private final PagoRepositorio pagoRepositorio;
    private final ContratoDetalleSoporte soporte;
    private final IVerificadorSuspension verificador;

    @Override
    public List<SuspensionDTORespuesta> listar(Long contratoId) {
        soporte.contrato(contratoId);
        return repositorio.findByContratoIdOrderByFechaInicioDesc(contratoId).stream()
                .map(verificador::aRespuesta).toList();
    }

    @Override
    @Transactional
    public SuspensionDTORespuesta crear(Long contratoId, SuspensionDTOPeticion peticion) {
        ContratoEntity contrato = soporte.contratoBloqueadoAunSuspendido(contratoId);
        validarEnEjecucion(contrato);
        validarPeriodo(contrato, peticion, null);
        SuspensionContratoEntity s = new SuspensionContratoEntity(contrato);
        asignar(s, peticion);
        repositorio.saveAndFlush(s);
        verificador.sincronizar(contrato, verificador.hoy(), null);
        return verificador.aRespuesta(s);
    }

    @Override
    @Transactional
    public SuspensionDTORespuesta actualizar(Long contratoId, Long suspensionId, SuspensionDTOPeticion peticion) {
        ContratoEntity contrato = soporte.contratoBloqueadoAunSuspendido(contratoId);
        validarEnEjecucion(contrato);
        SuspensionContratoEntity s = buscar(contratoId, suspensionId);
        validarPeriodo(contrato, peticion, suspensionId);
        asignar(s, peticion);
        repositorio.saveAndFlush(s);
        verificador.sincronizar(contrato, verificador.hoy(), s.getEstadoAnterior());
        return verificador.aRespuesta(s);
    }

    @Override
    @Transactional
    public void eliminar(Long contratoId, Long suspensionId) {
        ContratoEntity contrato = soporte.contratoBloqueadoAunSuspendido(contratoId);
        validarEnEjecucion(contrato);
        SuspensionContratoEntity s = buscar(contratoId, suspensionId);
        EstadoContrato anterior = s.getEstadoAnterior();
        repositorio.delete(s);
        repositorio.flush();
        verificador.sincronizar(contrato, verificador.hoy(), anterior);
    }

    @Override
    @Transactional
    public int sincronizarEstados(LocalDate fecha) {
        Set<Long> contratos = new LinkedHashSet<>(repositorio.contratosConSuspensionEn(fecha));
        contratos.addAll(repositorio.contratosSuspendidos());
        int cambiados = 0;
        for (Long id : contratos) {
            ContratoEntity contrato = contratoRepositorio.bloquear(id).orElse(null);
            if (contrato != null && verificador.sincronizar(contrato, fecha, null)) {
                cambiados++;
            }
        }
        return cambiados;
    }

    // ------------------------------------------------------------------ reglas

    /**
     * Solo un contrato en ejecución según las fechas que ya llegaron (o ya suspendido, que también lo
     * está): con inicio y sin terminación, o con una terminación que aún no llega.
     */
    private void validarEnEjecucion(ContratoEntity c) {
        if (c.estadoSegunFechas(verificador.hoy()) != EstadoContrato.EN_EJECUCION) {
            throw new ReglaNegocioException("Solo se puede suspender un contrato en ejecución; el contrato "
                    + c.getNumero() + " está " + c.getEstado());
        }
    }

    /**
     * Fin no anterior al inicio; inicio no anterior al del contrato; sin cruzarse con otra suspensión
     * (409); y sin pagos registrados en el periodo, porque en la suspensión la ejecución está detenida.
     */
    private void validarPeriodo(ContratoEntity c, SuspensionDTOPeticion p, Long excluirId) {
        if (p.getFechaFin().isBefore(p.getFechaInicio())) {
            throw new ReglaNegocioException("La fecha de fin de la suspensión (" + p.getFechaFin()
                    + ") no puede ser anterior a su fecha de inicio (" + p.getFechaInicio() + ")");
        }
        if (p.getFechaInicio().isBefore(c.getFechaInicio())) {
            throw new ReglaNegocioException("La suspensión no puede empezar (" + p.getFechaInicio()
                    + ") antes del inicio del contrato " + c.getNumero() + " (" + c.getFechaInicio() + ")");
        }
        if (c.getFechaTerminacion() != null && !p.getFechaFin().isBefore(c.getFechaTerminacion())) {
            throw new ReglaNegocioException("La suspensión debe terminar antes de la fecha de terminación del contrato "
                    + c.getNumero() + " (" + c.getFechaTerminacion() + "); termina el " + p.getFechaFin());
        }
        List<SuspensionContratoEntity> cruces = repositorio.buscarCruces(c.getId(), p.getFechaInicio(), p.getFechaFin(), excluirId);
        if (!cruces.isEmpty()) {
            SuspensionContratoEntity otra = cruces.get(0);
            throw new EntidadYaExisteException("La suspensión se cruza con otra del contrato " + c.getNumero()
                    + " (del " + otra.getFechaInicio() + " al " + otra.getFechaFin() + ")");
        }
        List<PagoEntity> pagos = pagoRepositorio.findByContratoIdAndFechaBetweenOrderByNumeroAsc(
                c.getId(), p.getFechaInicio(), p.getFechaFin());
        if (!pagos.isEmpty()) {
            PagoEntity pago = pagos.get(0);
            throw new ReglaNegocioException("El contrato " + c.getNumero() + " tiene pagos registrados en el periodo de la "
                    + "suspensión (el pago " + pago.getNumero() + " del " + pago.getFecha() + "): durante la suspensión "
                    + "la ejecución está detenida");
        }
    }

    private static void asignar(SuspensionContratoEntity s, SuspensionDTOPeticion p) {
        s.setFechaInicio(p.getFechaInicio());
        s.setFechaFin(p.getFechaFin());
        s.setMotivo(Textos.limpiar(p.getMotivo()));
    }

    private SuspensionContratoEntity buscar(Long contratoId, Long id) {
        return repositorio.findByIdAndContratoId(id, contratoId).orElseThrow(() -> new EntidadNoExisteException(
                "No existe la suspensión con id " + id + " en el contrato con id " + contratoId));
    }
}
