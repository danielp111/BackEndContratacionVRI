package co.edu.unicauca.contratacionvri.suspension.fachadaServicios.servicios;

import java.time.LocalDate;

import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.ContratoEntity;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.EstadoContrato;
import co.edu.unicauca.contratacionvri.suspension.accesoADatos.modelos.SuspensionContratoEntity;
import co.edu.unicauca.contratacionvri.suspension.fachadaServicios.DTORespuesta.SuspensionDTORespuesta;

/**
 * Lo que los demás dominios preguntan sobre las suspensiones. Lo usan los servicios del contrato,
 * su detalle, sus pagos y sus datos SIRECI para no modificar un contrato suspendido. La fuente de
 * verdad son las fechas de las suspensiones, no solo el estado guardado: así el bloqueo empieza y
 * termina el día exacto aunque la tarea diaria aún no haya corrido.
 */
public interface IVerificadorSuspension {

    /**
     * Pone al día el estado del contrato con las suspensiones y lanza ContratoSuspendidoException
     * (409) si una suspensión cubre la fecha de hoy.
     */
    void verificarNoSuspendido(ContratoEntity contrato);

    /**
     * Pone el estado del contrato de acuerdo con las suspensiones en la fecha: SUSPENDIDO (y guarda en
     * la suspensión el estado anterior) si una la cubre; si no, el estado anterior. Devuelve si cambió.
     *
     * @param respaldo estado anterior que se usa si ninguna suspensión lo tiene guardado (por ejemplo,
     *                 el de una suspensión que se acaba de borrar); puede ser nulo
     */
    boolean sincronizar(ContratoEntity contrato, LocalDate fecha, EstadoContrato respaldo);

    /** Hoy, según el reloj del negocio (hora de Colombia; fijo en las pruebas). */
    LocalDate hoy();

    /** La suspensión en la forma de la API; {@code vigente} según hoy. */
    SuspensionDTORespuesta aRespuesta(SuspensionContratoEntity suspension);

    /** La suspensión que cubre la fecha de hoy, o nulo. Para el detalle del contrato. */
    SuspensionDTORespuesta suspensionVigente(Long contratoId);

    /** 400 si la fecha (de un pago) cae dentro de una suspensión del contrato. */
    void validarFechaFueraDeSuspension(ContratoEntity contrato, LocalDate fecha, String queEs);

    /**
     * 400 si la fecha de terminación del contrato cae dentro de una suspensión o antes de que empiece
     * una: primero hay que acortar o borrar la suspensión.
     */
    void validarTerminacion(ContratoEntity contrato);
}
