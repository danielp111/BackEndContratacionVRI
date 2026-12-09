package co.edu.unicauca.contratacionvri.suspension.accesoADatos.repositorios;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import co.edu.unicauca.contratacionvri.suspension.accesoADatos.modelos.SuspensionContratoEntity;

public interface SuspensionContratoRepositorio extends JpaRepository<SuspensionContratoEntity, Long> {

    List<SuspensionContratoEntity> findByContratoIdOrderByFechaInicioDesc(Long contratoId);

    Optional<SuspensionContratoEntity> findByIdAndContratoId(Long id, Long contratoId);

    /** La suspensión que cubre la fecha (las de un contrato no se cruzan: a lo sumo una). */
    @Query("""
            SELECT s FROM SuspensionContratoEntity s
            WHERE s.contrato.id = :contratoId AND s.fechaInicio <= :fecha AND s.fechaFin >= :fecha""")
    Optional<SuspensionContratoEntity> buscarQueCubre(@Param("contratoId") Long contratoId, @Param("fecha") LocalDate fecha);

    /** Suspensiones del contrato que se cruzan con el periodo, sin contar la de id {@code excluirId}. */
    @Query("""
            SELECT s FROM SuspensionContratoEntity s
            WHERE s.contrato.id = :contratoId AND (:excluirId IS NULL OR s.id <> :excluirId)
              AND s.fechaInicio <= :fin AND s.fechaFin >= :inicio
            ORDER BY s.fechaInicio""")
    List<SuspensionContratoEntity> buscarCruces(@Param("contratoId") Long contratoId, @Param("inicio") LocalDate inicio,
                                               @Param("fin") LocalDate fin, @Param("excluirId") Long excluirId);

    /**
     * Suspensiones que terminan en la fecha o después. La fecha de terminación del contrato no puede
     * caer dentro de una suspensión ni antes de que empiece una: estas son las que lo impiden.
     */
    @Query("""
            SELECT s FROM SuspensionContratoEntity s
            WHERE s.contrato.id = :contratoId AND s.fechaFin >= :fecha
            ORDER BY s.fechaInicio""")
    List<SuspensionContratoEntity> buscarQueTerminanDesde(@Param("contratoId") Long contratoId, @Param("fecha") LocalDate fecha);

    /** La última suspensión que guardó el estado anterior: a ese estado vuelve el contrato. */
    Optional<SuspensionContratoEntity> findFirstByContratoIdAndEstadoAnteriorIsNotNullOrderByFechaInicioDesc(Long contratoId);

    /** Contratos con una suspensión que cubre la fecha: deben estar SUSPENDIDOS. */
    @Query("""
            SELECT DISTINCT s.contrato.id FROM SuspensionContratoEntity s
            WHERE s.fechaInicio <= :fecha AND s.fechaFin >= :fecha""")
    List<Long> contratosConSuspensionEn(@Param("fecha") LocalDate fecha);

    /** Contratos SUSPENDIDOS: deben seguir así solo si una suspensión cubre la fecha. */
    @Query("""
            SELECT c.id FROM ContratoEntity c
            WHERE c.estado = co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.EstadoContrato.SUSPENDIDO""")
    List<Long> contratosSuspendidos();
}
