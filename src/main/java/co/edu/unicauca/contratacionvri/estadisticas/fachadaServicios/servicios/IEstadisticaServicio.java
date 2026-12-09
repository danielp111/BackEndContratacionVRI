package co.edu.unicauca.contratacionvri.estadisticas.fachadaServicios.servicios;

import java.time.LocalDate;

import co.edu.unicauca.contratacionvri.estadisticas.fachadaServicios.DTORespuesta.ConteoDTORespuesta;
import co.edu.unicauca.contratacionvri.estadisticas.fachadaServicios.DTORespuesta.ConteoPorEstadoDTORespuesta;
import co.edu.unicauca.contratacionvri.estadisticas.fachadaServicios.DTORespuesta.ConteoPorFechaDTORespuesta;
import co.edu.unicauca.contratacionvri.estadisticas.fachadaServicios.DTORespuesta.ConteoPorFuenteDTORespuesta;
import co.edu.unicauca.contratacionvri.estadisticas.fachadaServicios.DTORespuesta.ConteoPorProyectoDTORespuesta;

/**
 * Estadísticas de contratos. No cuentan los anulados (números que no se usaron) y las ven todos los
 * roles (ADMIN, ABOGADO y VICERRECTOR). {@code anio} nulo = todos los años. Los rangos de fechas
 * incluyen ambos extremos.
 */
public interface IEstadisticaServicio {

    ConteoPorFuenteDTORespuesta contarPorFuenteFinanciacion(Integer anio);

    /** 400 si hasta es anterior a desde. */
    ConteoPorEstadoDTORespuesta contarPorEstado(LocalDate suscripcionDesde, LocalDate suscripcionHasta);

    ConteoPorProyectoDTORespuesta contarPorProyecto(Integer anio);

    /** Contratos asociados al proyecto (0 si no tiene); 404 si el proyecto no existe. */
    ConteoDTORespuesta contarDeProyecto(Integer idProyecto, Integer anio);

    /** Cantidad y lista de contratos; 400 si hasta es anterior a desde. */
    ConteoPorFechaDTORespuesta contarPorTerminacionPactada(LocalDate desde, LocalDate hasta);

    /** Cantidad y lista de contratos; 400 si hasta es anterior a desde. */
    ConteoPorFechaDTORespuesta contarPorTerminacion(LocalDate desde, LocalDate hasta);
}
