package co.edu.unicauca.contratacionvri.contrato.accesoADatos.repositorios;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.ModificacionEntity;

@Repository
public interface ModificacionRepositorio extends JpaRepository<ModificacionEntity, Long> {

    @Query("""
            SELECT m FROM ModificacionEntity m JOIN FETCH m.tipoAdicion
            WHERE m.contrato.id = :contratoId
            ORDER BY m.fecha, m.id
            """)
    List<ModificacionEntity> buscarDelContrato(@Param("contratoId") Long contratoId);

    Optional<ModificacionEntity> findByIdAndContratoId(Long id, Long contratoId);

    /**
     * Suma de las adiciones en valor del contrato, sin contar la de id idExcluir (la que se edita; null
     * = todas). Null si no hay ninguna con valor. Tope: el 50 % del valor inicial.
     */
    @Query("""
            SELECT SUM(m.valor) FROM ModificacionEntity m
            WHERE m.contrato.id = :contratoId AND (:idExcluir IS NULL OR m.id <> :idExcluir)
            """)
    BigDecimal sumarValor(@Param("contratoId") Long contratoId, @Param("idExcluir") Long idExcluir);

    /** Filas [contratoId, suma de valores, suma de días] de los contratos dados. */
    @Query("""
            SELECT m.contrato.id, SUM(m.valor), SUM(m.dias) FROM ModificacionEntity m
            WHERE m.contrato.id IN :contratoIds
            GROUP BY m.contrato.id
            """)
    List<Object[]> totales(@Param("contratoIds") Collection<Long> contratoIds);

    /** Como {@link #totales}, pero solo con las filas de fecha hasta el corte (reporte SIRECI). */
    @Query("""
            SELECT m.contrato.id, SUM(m.valor), SUM(m.dias) FROM ModificacionEntity m
            WHERE m.contrato.id IN :contratoIds AND m.fecha <= :corte
            GROUP BY m.contrato.id
            """)
    List<Object[]> totalesHasta(@Param("contratoIds") Collection<Long> contratoIds, @Param("corte") LocalDate corte);
}
