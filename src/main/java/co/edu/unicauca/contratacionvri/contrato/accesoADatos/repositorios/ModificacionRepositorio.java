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

    /** La mayor adición en valor del contrato (null si no tiene): tope del 50 % del valor inicial. */
    @Query("SELECT MAX(m.valor) FROM ModificacionEntity m WHERE m.contrato.id = :contratoId")
    BigDecimal mayorValor(@Param("contratoId") Long contratoId);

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
