package co.edu.unicauca.contratacionvri.contrato.accesoADatos.repositorios;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.ContratoEntity;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.EstadoContrato;
import jakarta.persistence.LockModeType;

@Repository
public interface ContratoRepositorio extends JpaRepository<ContratoEntity, Long>, JpaSpecificationExecutor<ContratoEntity> {

    /** Búsquedas paginadas: trae en la misma consulta lo que muestra cada fila del listado. */
    @Override
    @EntityGraph(attributePaths = {"serie", "tipoContrato", "contratista", "responsable"})
    Page<ContratoEntity> findAll(Specification<ContratoEntity> especificacion, Pageable pagina);

    /** Detalle del contrato con sus relaciones. */
    @EntityGraph(attributePaths = {"serie", "tipoContrato", "responsable", "claseContrato", "contratista",
            "ordenadorGasto", "tipoSeguimiento", "presupuesto"})
    Optional<ContratoEntity> findConDetalleById(Long id);

    /** Otros contratos (no anulados) del contratista en el año: aviso de posible fraccionamiento. */
    @Query("""
            SELECT c FROM ContratoEntity c JOIN FETCH c.serie
            WHERE c.contratista.id = :contratistaId AND c.anio = :anio AND c.estado <> :anulado
              AND (:idExcluir IS NULL OR c.id <> :idExcluir)
            ORDER BY c.consecutivo
            """)
    List<ContratoEntity> buscarOtrosDelContratista(@Param("contratistaId") Long contratistaId,
                                                  @Param("anio") Integer anio,
                                                  @Param("idExcluir") Long idExcluir,
                                                  @Param("anulado") EstadoContrato anulado);

    /**
     * Bloquea la fila del contrato (SELECT ... FOR UPDATE) hasta que termine la transacción. Lo usan
     * los cambios que tocan el dinero (pagos, modificaciones): dos pagos simultáneos no reciben el
     * mismo número ni dejan el saldo negativo. La fila ya existe, así que no hay bloqueo de huecos.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM ContratoEntity c WHERE c.id = :id")
    Optional<ContratoEntity> bloquear(@Param("id") Long id);

    /**
     * Contratos que entran en un periodo del reporte SIRECI: suscritos hasta la fecha de corte, no
     * anulados y vivos en el periodo (sin acta final o con acta final desde el primer día del periodo:
     * el contrato liquidado en el mes se reporta ese mes por última vez). Orden: año, serie y consecutivo.
     */
    @EntityGraph(attributePaths = {"serie", "claseContrato", "contratista", "ordenadorGasto", "tipoSeguimiento", "presupuesto"})
    @Query("""
            SELECT c FROM ContratoEntity c
            WHERE c.estado <> :anulado
              AND c.fechaSuscripcion IS NOT NULL AND c.fechaSuscripcion <= :corte
              AND (c.fechaActaFinal IS NULL OR c.fechaActaFinal >= :inicioPeriodo)
            ORDER BY c.anio, c.serie.codigo, CASE WHEN c.consecutivo IS NULL THEN 1 ELSE 0 END, c.consecutivo, c.id
            """)
    List<ContratoEntity> buscarParaSireci(@Param("inicioPeriodo") LocalDate inicioPeriodo,
                                          @Param("corte") LocalDate corte,
                                          @Param("anulado") EstadoContrato anulado);

    /**
     * Ids de los contratos cuyo estado guardado puede no corresponder a sus fechas: se quedó atrás de
     * una fecha que ya llegó (una suscripción, un inicio, una terminación o un acta final registrados a
     * futuro), o tiene alguna fecha futura (los guardados antes de que cada estado empezara el día de su
     * fecha quedaron adelantados, p. ej. TERMINADO con la terminación por llegar). No toca los anulados
     * ni los suspendidos: la tarea diaria los pone al día con recalcularEstado, que no cambia los que
     * ya están bien.
     */
    @Query("""
            SELECT c.id FROM ContratoEntity c
            WHERE c.estado NOT IN :excluidos
              AND ((c.fechaActaFinal IS NOT NULL AND c.fechaActaFinal <= :hoy AND c.estado <> :liquidado)
                OR (c.fechaTerminacion IS NOT NULL AND c.fechaTerminacion <= :hoy AND c.estado NOT IN :desdeTerminado)
                OR (c.fechaInicio IS NOT NULL AND c.fechaInicio <= :hoy AND c.estado IN :antesDeEjecucion)
                OR (c.fechaSuscripcion IS NOT NULL AND c.fechaSuscripcion <= :hoy AND c.estado = :enTramite)
                OR c.fechaSuscripcion > :hoy OR c.fechaInicio > :hoy
                OR c.fechaTerminacion > :hoy OR c.fechaActaFinal > :hoy)
            ORDER BY c.id
            """)
    List<Long> buscarConEstadoPorRevisar(@Param("hoy") LocalDate hoy,
                                       @Param("excluidos") List<EstadoContrato> excluidos,
                                       @Param("liquidado") EstadoContrato liquidado,
                                       @Param("desdeTerminado") List<EstadoContrato> desdeTerminado,
                                       @Param("antesDeEjecucion") List<EstadoContrato> antesDeEjecucion,
                                       @Param("enTramite") EstadoContrato enTramite);

    boolean existsByTipoContratoId(Long tipoContratoId);

    boolean existsBySerieId(Long serieId);

    /** Sin distinguir mayúsculas ni tildes (collation de la base). */
    boolean existsByNumeroHeredado(String numeroHeredado);

    boolean existsBySerieIdAndAnioAndConsecutivo(Long serieId, Integer anio, Integer consecutivo);

    boolean existsByOrdenadorGastoId(Long ordenadorGastoId);
}
