package co.edu.unicauca.contratacionvri.reportesireci.accesoADatos.repositorios;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import co.edu.unicauca.contratacionvri.reportesireci.accesoADatos.modelos.ReporteSireciContratoEntity;

/** Filas del reporte SIRECI por periodo (año y mes). */
@Repository
public interface ReporteSireciContratoRepositorio extends JpaRepository<ReporteSireciContratoEntity, Long> {

    /** Filas de un periodo en el orden del reporte. */
    @Query("""
            SELECT r FROM ReporteSireciContratoEntity r
            WHERE r.anio = :anio AND r.mes = :mes
            ORDER BY r.posicion
            """)
    List<ReporteSireciContratoEntity> buscarDelPeriodo(@Param("anio") int anio, @Param("mes") int mes);

    boolean existsByAnioAndMes(Integer anio, Integer mes);

    long countByContratoId(Long contratoId);

    /** Borra las filas de un periodo para volver a generarlo. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM ReporteSireciContratoEntity r WHERE r.anio = :anio AND r.mes = :mes")
    int borrarPeriodo(@Param("anio") int anio, @Param("mes") int mes);

    /**
     * Periodos generados, el más reciente primero: [anio, mes, contratos, fecha de corte, última generación].
     */
    @Query("""
            SELECT r.anio, r.mes, COUNT(r), MAX(r.fechaCorte), MAX(r.fechaGeneracion)
            FROM ReporteSireciContratoEntity r
            GROUP BY r.anio, r.mes
            ORDER BY r.anio DESC, r.mes DESC
            """)
    List<Object[]> periodos();

    /** Periodos generados después del indicado (para no regenerar uno viejo y desordenar la columna F). */
    @Query("""
            SELECT COUNT(r) FROM ReporteSireciContratoEntity r
            WHERE r.anio > :anio OR (r.anio = :anio AND r.mes > :mes)
            """)
    long contarPosteriores(@Param("anio") int anio, @Param("mes") int mes);

    /** Veces que cada contrato se reportó en periodos anteriores al indicado: [contratoId, veces]. */
    @Query("""
            SELECT r.contrato.id, COUNT(r) FROM ReporteSireciContratoEntity r
            WHERE r.contrato.id IN :contratoIds
              AND (r.anio < :anio OR (r.anio = :anio AND r.mes < :mes))
            GROUP BY r.contrato.id
            """)
    List<Object[]> contarAnteriores(@Param("contratoIds") Collection<Long> contratoIds,
                                    @Param("anio") int anio, @Param("mes") int mes);
}
