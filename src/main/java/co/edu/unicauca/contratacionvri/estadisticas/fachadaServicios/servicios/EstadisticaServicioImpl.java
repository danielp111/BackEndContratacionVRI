package co.edu.unicauca.contratacionvri.estadisticas.fachadaServicios.servicios;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.edu.unicauca.contratacionvri.catalogo.accesoADatos.modelos.CodigoCatalogo;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.EstadoContrato;
import co.edu.unicauca.contratacionvri.estadisticas.accesoADatos.modelos.FilaConteo;
import co.edu.unicauca.contratacionvri.estadisticas.accesoADatos.modelos.FilaConteoEstado;
import co.edu.unicauca.contratacionvri.estadisticas.accesoADatos.modelos.FilaContratoFecha;
import co.edu.unicauca.contratacionvri.estadisticas.accesoADatos.repositorios.EstadisticaRepositorio;
import co.edu.unicauca.contratacionvri.estadisticas.fachadaServicios.DTORespuesta.ContratoFechaDTORespuesta;
import co.edu.unicauca.contratacionvri.estadisticas.fachadaServicios.DTORespuesta.ConteoDTORespuesta;
import co.edu.unicauca.contratacionvri.estadisticas.fachadaServicios.DTORespuesta.ConteoEstadoDTORespuesta;
import co.edu.unicauca.contratacionvri.estadisticas.fachadaServicios.DTORespuesta.ConteoPorEstadoDTORespuesta;
import co.edu.unicauca.contratacionvri.estadisticas.fachadaServicios.DTORespuesta.ConteoPorFechaDTORespuesta;
import co.edu.unicauca.contratacionvri.estadisticas.fachadaServicios.DTORespuesta.ConteoPorFuenteDTORespuesta;
import co.edu.unicauca.contratacionvri.estadisticas.fachadaServicios.DTORespuesta.ConteoPorProyectoDTORespuesta;
import co.edu.unicauca.contratacionvri.excepciones.excepcionesPropias.ReglaNegocioException;
import co.edu.unicauca.contratacionvri.proyecto.fachadaServicios.DTORespuesta.ProyectoDTORespuesta;
import co.edu.unicauca.contratacionvri.proyecto.fachadaServicios.servicios.IProyectoServicio;
import co.edu.unicauca.contratacionvri.tipocontrato.fachadaServicios.servicios.INumeracionServicio;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EstadisticaServicioImpl implements IEstadisticaServicio {

    private final EstadisticaRepositorio repositorio;
    private final IProyectoServicio proyectos;

    @Override
    public ConteoPorFuenteDTORespuesta contarPorFuenteFinanciacion(Integer anio) {
        int vigencia = vigencia(anio);
        List<ConteoDTORespuesta> fuentes = aConteos(
                repositorio.contarPorFuenteFinanciacion(CodigoCatalogo.FUENTE_FINANCIACION, vigencia));
        return new ConteoPorFuenteDTORespuesta(anio, repositorio.contarContratos(vigencia),
                repositorio.contarSinFuenteFinanciacion(vigencia), fuentes);
    }

    @Override
    public ConteoPorEstadoDTORespuesta contarPorEstado(LocalDate suscripcionDesde, LocalDate suscripcionHasta) {
        validarRango("suscripción", suscripcionDesde, suscripcionHasta, "suscripcionHasta");
        Map<String, Long> porEstado = repositorio.contarPorEstado(suscripcionDesde, suscripcionHasta).stream()
                .collect(Collectors.toMap(FilaConteoEstado::getEstado, FilaConteoEstado::getCantidad));
        // Los estados en el orden del ciclo de vida, también los que no tienen contratos. Sin ANULADO:
        // solo se anula un contrato en trámite y los anulados no cuentan.
        List<ConteoEstadoDTORespuesta> estados = Arrays.stream(EstadoContrato.values())
                .filter(e -> e != EstadoContrato.ANULADO)
                .map(e -> new ConteoEstadoDTORespuesta(e, porEstado.getOrDefault(e.name(), 0L)))
                .toList();
        long total = estados.stream().mapToLong(ConteoEstadoDTORespuesta::getCantidad).sum();
        return new ConteoPorEstadoDTORespuesta(suscripcionDesde, suscripcionHasta, total, estados);
    }

    @Override
    public ConteoPorProyectoDTORespuesta contarPorProyecto(Integer anio) {
        int vigencia = vigencia(anio);
        return new ConteoPorProyectoDTORespuesta(anio, repositorio.contarContratos(vigencia),
                repositorio.contarSinProyecto(vigencia), aConteos(repositorio.contarPorProyecto(vigencia)));
    }

    @Override
    public ConteoDTORespuesta contarDeProyecto(Integer idProyecto, Integer anio) {
        ProyectoDTORespuesta proyecto = proyectos.consultarPorId(idProyecto); // 404 si no existe
        return new ConteoDTORespuesta(proyecto.getIdProyecto().longValue(), proyecto.getNombre(),
                repositorio.contarDeProyecto(idProyecto, vigencia(anio)));
    }

    @Override
    public ConteoPorFechaDTORespuesta contarPorTerminacionPactada(LocalDate desde, LocalDate hasta) {
        validarRango("terminación pactada", desde, hasta, "hasta");
        return aConteoPorFecha(desde, hasta, repositorio.listarPorTerminacionPactada(desde, hasta));
    }

    @Override
    public ConteoPorFechaDTORespuesta contarPorTerminacion(LocalDate desde, LocalDate hasta) {
        validarRango("terminación", desde, hasta, "hasta");
        return aConteoPorFecha(desde, hasta, repositorio.listarPorTerminacion(desde, hasta));
    }

    /** El año pedido, o el valor que no filtra por vigencia. */
    private static int vigencia(Integer anio) {
        return anio == null ? EstadisticaRepositorio.TODOS_LOS_ANIOS : anio;
    }

    private static ConteoPorFechaDTORespuesta aConteoPorFecha(LocalDate desde, LocalDate hasta,
                                                              List<FilaContratoFecha> filas) {
        List<ContratoFechaDTORespuesta> contratos = filas.stream()
                .map(f -> new ContratoFechaDTORespuesta(f.getId(),
                        f.getHeredado() != null ? f.getHeredado()
                                : INumeracionServicio.formatear(f.getSerie(), f.getConsecutivo()), f.getAnio(),
                        EstadoContrato.valueOf(f.getEstado()), f.getObjeto(), f.getContratista(), f.getFecha()))
                .toList();
        return new ConteoPorFechaDTORespuesta(desde, hasta, contratos.size(), contratos);
    }

    private static List<ConteoDTORespuesta> aConteos(List<FilaConteo> filas) {
        return filas.stream().map(f -> new ConteoDTORespuesta(f.getId(), f.getNombre(), f.getCantidad())).toList();
    }

    private static void validarRango(String nombre, LocalDate desde, LocalDate hasta, String campo) {
        if (hasta.isBefore(desde)) {
            throw new ReglaNegocioException("En el filtro de fecha de " + nombre + ", la fecha hasta (" + hasta
                    + ") no puede ser anterior a la fecha desde (" + desde + ")", campo);
        }
    }
}
