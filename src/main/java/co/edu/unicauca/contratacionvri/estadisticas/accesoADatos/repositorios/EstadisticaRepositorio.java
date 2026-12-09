package co.edu.unicauca.contratacionvri.estadisticas.accesoADatos.repositorios;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.ContratoEntity;
import co.edu.unicauca.contratacionvri.estadisticas.accesoADatos.modelos.FilaConteo;
import co.edu.unicauca.contratacionvri.estadisticas.accesoADatos.modelos.FilaConteoEstado;
import co.edu.unicauca.contratacionvri.estadisticas.accesoADatos.modelos.FilaContratoFecha;

/**
 * Conteos de contratos para las estadísticas, con SQL nativo. Solo lectura: no expone save ni delete.
 * Los anulados no cuentan: son números asignados que no se usaron. El parámetro {@code anio} filtra
 * por la vigencia del contrato; {@link #TODOS_LOS_ANIOS} (0) = todos (se usa 0 y no null porque H2 no
 * infiere el tipo de un parámetro nulo en {@code :anio IS NULL}). Las consultas usan SQL que corre
 * igual en MySQL y en H2 (modo MySQL) de las pruebas.
 */
public interface EstadisticaRepositorio extends Repository<ContratoEntity, Long> {

    /** Valor de {@code anio} que no filtra por vigencia. */
    int TODOS_LOS_ANIOS = 0;

    @Query(value = """
            SELECT COUNT(*) FROM contrato c
            WHERE c.estado <> 'ANULADO' AND (:anio = 0 OR c.anio = :anio)
            """, nativeQuery = true)
    long contarContratos(@Param("anio") int anio);

    /** Cada ítem del catálogo de fuentes de financiación con sus contratos, también los que tienen 0. */
    @Query(value = """
            SELECT ci.id AS id, ci.nombre AS nombre, COUNT(c.id) AS cantidad
            FROM catalogo_item ci
            JOIN catalogo ca ON ca.id = ci.catalogo_id
            LEFT JOIN contrato_presupuesto cp ON cp.fuente_financiacion_id = ci.id
            LEFT JOIN contrato c ON c.id = cp.contrato_id
                AND c.estado <> 'ANULADO' AND (:anio = 0 OR c.anio = :anio)
            WHERE ca.codigo = :catalogo
            GROUP BY ci.id, ci.nombre, ci.orden
            ORDER BY ci.orden, ci.nombre
            """, nativeQuery = true)
    List<FilaConteo> contarPorFuenteFinanciacion(@Param("catalogo") String codigoCatalogo, @Param("anio") int anio);

    @Query(value = """
            SELECT COUNT(*)
            FROM contrato c
            LEFT JOIN contrato_presupuesto cp ON cp.contrato_id = c.id
            WHERE cp.fuente_financiacion_id IS NULL
              AND c.estado <> 'ANULADO' AND (:anio = 0 OR c.anio = :anio)
            """, nativeQuery = true)
    long contarSinFuenteFinanciacion(@Param("anio") int anio);

    /** Contratos con fecha de suscripción en el rango (ambos extremos incluidos), por estado. */
    @Query(value = """
            SELECT c.estado AS estado, COUNT(*) AS cantidad
            FROM contrato c
            WHERE c.fecha_suscripcion BETWEEN :desde AND :hasta AND c.estado <> 'ANULADO'
            GROUP BY c.estado
            """, nativeQuery = true)
    List<FilaConteoEstado> contarPorEstado(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

    /** Los proyectos que tienen contratos, de más a menos contratos. */
    @Query(value = """
            SELECT p.id_proyecto AS id, p.nombre AS nombre, COUNT(*) AS cantidad
            FROM contrato_presupuesto cp
            JOIN contrato c ON c.id = cp.contrato_id
            JOIN proyecto p ON p.id_proyecto = cp.proyecto_id
            WHERE c.estado <> 'ANULADO' AND (:anio = 0 OR c.anio = :anio)
            GROUP BY p.id_proyecto, p.nombre
            ORDER BY COUNT(*) DESC, p.id_proyecto
            """, nativeQuery = true)
    List<FilaConteo> contarPorProyecto(@Param("anio") int anio);

    @Query(value = """
            SELECT COUNT(*)
            FROM contrato_presupuesto cp
            JOIN contrato c ON c.id = cp.contrato_id
            WHERE cp.proyecto_id = :idProyecto
              AND c.estado <> 'ANULADO' AND (:anio = 0 OR c.anio = :anio)
            """, nativeQuery = true)
    long contarDeProyecto(@Param("idProyecto") Integer idProyecto, @Param("anio") int anio);

    @Query(value = """
            SELECT COUNT(*)
            FROM contrato c
            LEFT JOIN contrato_presupuesto cp ON cp.contrato_id = c.id
            WHERE cp.proyecto_id IS NULL
              AND c.estado <> 'ANULADO' AND (:anio = 0 OR c.anio = :anio)
            """, nativeQuery = true)
    long contarSinProyecto(@Param("anio") int anio);

    /** Contratos con terminación pactada en el rango, por fecha y luego por número. */
    @Query(value = """
            SELECT c.id AS id, s.codigo AS serie, c.consecutivo AS consecutivo, c.numero_heredado AS heredado, c.anio AS anio,
                   c.estado AS estado, c.objeto AS objeto, t.nombre_completo AS contratista,
                   c.fecha_terminacion_pactada AS fecha
            FROM contrato c
            JOIN serie_documental s ON s.id = c.serie_id
            LEFT JOIN tercero t ON t.id = c.contratista_id
            WHERE c.fecha_terminacion_pactada BETWEEN :desde AND :hasta AND c.estado <> 'ANULADO'
            ORDER BY c.fecha_terminacion_pactada, c.anio, s.codigo, c.consecutivo IS NULL, c.consecutivo, c.id
            """, nativeQuery = true)
    List<FilaContratoFecha> listarPorTerminacionPactada(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

    /** Contratos con terminación (real) en el rango, por fecha y luego por número. */
    @Query(value = """
            SELECT c.id AS id, s.codigo AS serie, c.consecutivo AS consecutivo, c.numero_heredado AS heredado, c.anio AS anio,
                   c.estado AS estado, c.objeto AS objeto, t.nombre_completo AS contratista,
                   c.fecha_terminacion AS fecha
            FROM contrato c
            JOIN serie_documental s ON s.id = c.serie_id
            LEFT JOIN tercero t ON t.id = c.contratista_id
            WHERE c.fecha_terminacion BETWEEN :desde AND :hasta AND c.estado <> 'ANULADO'
            ORDER BY c.fecha_terminacion, c.anio, s.codigo, c.consecutivo IS NULL, c.consecutivo, c.id
            """, nativeQuery = true)
    List<FilaContratoFecha> listarPorTerminacion(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);
}
