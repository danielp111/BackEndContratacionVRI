package co.edu.unicauca.contratacionvri.contrato.fachadaServicios.servicios;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.edu.unicauca.contratacionvri.suspension.fachadaServicios.servicios.IVerificadorSuspension;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.ContratoEntity;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.EstadoContrato;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.PagoEntity;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.repositorios.PagoRepositorio;
import co.edu.unicauca.contratacionvri.contrato.fachadaServicios.DTOPeticion.PagoDTOPeticion;
import co.edu.unicauca.contratacionvri.contrato.fachadaServicios.DTORespuesta.PagoDTORespuesta;
import co.edu.unicauca.contratacionvri.excepciones.excepcionesPropias.EntidadNoExisteException;
import co.edu.unicauca.contratacionvri.excepciones.excepcionesPropias.ReglaNegocioException;
import co.edu.unicauca.contratacionvri.seguridad.UsuarioActual;
import lombok.RequiredArgsConstructor;

/**
 * Pagos del contrato (los registra el financiero). El número lo asigna el sistema: consecutivo desde 1,
 * y no pasa del número de pagos pactados. Un contrato liquidado (a la fecha de hoy) no admite cambios en
 * sus pagos. Cada cambio bloquea la fila del contrato, así dos pagos simultáneos no reciben el mismo
 * número ni dejan el saldo negativo. Solo el último pago se corrige o se borra, para no romper la numeración.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PagoServicio {

    private final PagoRepositorio repositorio;
    private final ContratoDetalleSoporte soporte;
    private final UsuarioActual usuarioActual;
    private final IVerificadorSuspension suspensiones;

    public List<PagoDTORespuesta> listar(Long contratoId) {
        soporte.contrato(contratoId);
        return repositorio.findByContratoIdOrderByNumeroAsc(contratoId).stream()
                .map(p -> aRespuesta(p, null, List.of())).toList();
    }

    @Transactional
    public PagoDTORespuesta crear(Long contratoId, PagoDTOPeticion p) {
        ContratoEntity contrato = soporte.contratoBloqueado(contratoId);
        if (contrato.getFechaInicio() == null) {
            throw new ReglaNegocioException("Solo se pueden registrar pagos de un contrato con fecha de inicio; el contrato "
                    + contrato.getNumero() + " está " + contrato.getEstado());
        }
        noLiquidado(contrato);
        int numero = repositorio.ultimoNumero(contratoId) + 1;
        validarPactados(contrato, numero);
        validarFecha(contrato, p);
        PagoEntity pago = new PagoEntity(contrato, numero, usuarioActual.referencia());
        pago.setValor(p.getValor());
        pago.setFecha(p.getFecha());
        repositorio.save(pago);
        soporte.validarSaldo(contrato);
        return aRespuesta(pago, saldo(contrato), List.of());
    }

    @Transactional
    public PagoDTORespuesta actualizar(Long contratoId, Long id, PagoDTOPeticion p) {
        ContratoEntity contrato = soporte.contratoBloqueado(contratoId);
        noLiquidado(contrato);
        PagoEntity pago = ultimo(contrato, id, "modificar");
        validarFecha(contrato, p);
        pago.setValor(p.getValor());
        pago.setFecha(p.getFecha());
        repositorio.save(pago);
        soporte.validarSaldo(contrato);
        return aRespuesta(pago, saldo(contrato), List.of());
    }

    /**
     * Con el acta final registrada pero aún por llegar (el contrato no está liquidado todavía) tampoco se
     * borra: el acta final exige los N pagos pactados, y con esta regla el contrato tiene exactamente N.
     */
    @Transactional
    public void eliminar(Long contratoId, Long id) {
        ContratoEntity contrato = soporte.contratoBloqueado(contratoId);
        noLiquidado(contrato);
        PagoEntity pago = ultimo(contrato, id, "borrar");
        if (contrato.getFechaActaFinal() != null) {
            throw new ReglaNegocioException("El contrato " + contrato.getNumero() + " tiene acta final registrada ("
                    + contrato.getFechaActaFinal().format(ContratoDetalleSoporte.FECHA) + "), que exige sus "
                    + contrato.getNumeroPagos() + " pagos pactados: el pago " + pago.getNumero() + " no se puede borrar");
        }
        repositorio.delete(pago);
    }

    /** Un contrato liquidado a la fecha de hoy (el acta final ya llegó) no admite cambios en sus pagos. */
    private void noLiquidado(ContratoEntity contrato) {
        if (contrato.estadoSegunFechas(suspensiones.hoy()) == EstadoContrato.LIQUIDADO) {
            throw new ReglaNegocioException("El contrato " + contrato.getNumero()
                    + " está liquidado: no admite cambios en sus pagos");
        }
    }

    /** No se registran más pagos de los pactados; sin número de pagos pactados, ninguno. */
    private static void validarPactados(ContratoEntity contrato, int numero) {
        Integer pactados = contrato.getNumeroPagos();
        if (pactados == null || pactados == 0) {
            throw new ReglaNegocioException("Registre primero el número de pagos pactados del contrato " + contrato.getNumero());
        }
        if (numero > pactados) {
            throw new ReglaNegocioException("El contrato " + contrato.getNumero() + " pactó " + pactados
                    + (pactados == 1 ? " pago y ya lo tiene registrado" : " pagos y ya los tiene registrados")
                    + ": no admite el pago " + numero);
        }
    }

    /** Solo el último pago se modifica o se borra. */
    private PagoEntity ultimo(ContratoEntity contrato, Long id, String accion) {
        PagoEntity pago = repositorio.findByIdAndContratoId(id, contrato.getId()).orElseThrow(() ->
                new EntidadNoExisteException("No existe el pago con id " + id + " en el contrato con id " + contrato.getId()));
        int ultimo = repositorio.ultimoNumero(contrato.getId());
        if (pago.getNumero() != ultimo) {
            throw new ReglaNegocioException("Solo se puede " + accion + " el último pago (el " + ultimo + "); el pago "
                    + pago.getNumero() + " no");
        }
        return pago;
    }

    /**
     * Entre el inicio y el fin de la ejecución: la fecha de terminación si ya se registró; si no, la
     * terminación estimada (inicio + plazo total con las adiciones en tiempo − 1). Y fuera de las
     * suspensiones del contrato, también de las ya terminadas: en ellas la ejecución estuvo detenida.
     */
    private void validarFecha(ContratoEntity contrato, PagoDTOPeticion p) {
        ContratoDetalleSoporte.noAnteriorA(p.getFecha(), "del pago", contrato.getFechaInicio(), "inicio");
        suspensiones.validarFechaFueraDeSuspension(contrato, p.getFecha(), "del pago");
        LocalDate fin = soporte.finEjecucion(contrato);
        if (p.getFecha() != null && fin != null && p.getFecha().isAfter(fin)) {
            throw new ReglaNegocioException("La fecha del pago (" + p.getFecha().format(ContratoDetalleSoporte.FECHA)
                    + ") no puede ser posterior al fin de la ejecución del contrato " + contrato.getNumero()
                    + " (" + fin.format(ContratoDetalleSoporte.FECHA) + "): ya cumplió su plazo");
        }
    }

    private BigDecimal saldo(ContratoEntity contrato) {
        return soporte.resumen(contrato).getSaldo();
    }

    private static PagoDTORespuesta aRespuesta(PagoEntity p, BigDecimal saldo, List<String> advertencias) {
        return new PagoDTORespuesta(p.getId(), p.getNumero(), p.getValor(), p.getFecha(),
                p.getRegistradoPor() == null ? null : p.getRegistradoPor().getId(), saldo, advertencias);
    }
}
