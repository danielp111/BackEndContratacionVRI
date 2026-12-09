package co.edu.unicauca.contratacionvri.suspension.fachadaServicios.servicios;

import java.time.LocalDate;
import java.util.List;

import co.edu.unicauca.contratacionvri.suspension.fachadaServicios.DTOPeticion.SuspensionDTOPeticion;
import co.edu.unicauca.contratacionvri.suspension.fachadaServicios.DTORespuesta.SuspensionDTORespuesta;

/** Suspensiones del contrato: registrarlas, corregirlas o terminarlas antes, y el estado SUSPENDIDO. */
public interface ISuspensionServicio {

    /** Las suspensiones del contrato, la más reciente primero. */
    List<SuspensionDTORespuesta> listar(Long contratoId);

    /** Solo en un contrato en ejecución (o ya suspendido). Si la suspensión cubre hoy, lo suspende de una vez. */
    SuspensionDTORespuesta crear(Long contratoId, SuspensionDTOPeticion peticion);

    /** Corrige el periodo o el motivo; para terminarla antes, se adelanta la fecha de fin. */
    SuspensionDTORespuesta actualizar(Long contratoId, Long suspensionId, SuspensionDTOPeticion peticion);

    /** Si era la vigente, el contrato vuelve a su estado anterior. */
    void eliminar(Long contratoId, Long suspensionId);

    /**
     * Pone al día el estado de todos los contratos en la fecha: SUSPENDIDO los que entran en una
     * suspensión y su estado anterior los que salen. La llama la tarea diaria. Devuelve cuántos cambiaron.
     */
    int sincronizarEstados(LocalDate fecha);
}
