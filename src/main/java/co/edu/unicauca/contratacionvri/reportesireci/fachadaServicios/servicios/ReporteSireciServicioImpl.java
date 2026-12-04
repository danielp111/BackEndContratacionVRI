package co.edu.unicauca.contratacionvri.reportesireci.fachadaServicios.servicios;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.edu.unicauca.contratacionvri.catalogo.accesoADatos.modelos.CodigoCatalogo;
import co.edu.unicauca.contratacionvri.catalogo.fachadaServicios.servicios.ICatalogoItemServicio;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.ContratoEntity;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.ContratoSeguimientoEntity;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.EstadoContrato;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.repositorios.ContratoRepositorio;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.repositorios.ContratoSeguimientoRepositorio;
import co.edu.unicauca.contratacionvri.contrato.fachadaServicios.DTORespuesta.ResumenContratoDTORespuesta;
import co.edu.unicauca.contratacionvri.contrato.fachadaServicios.servicios.ResumenContratoServicio;
import co.edu.unicauca.contratacionvri.excepciones.excepcionesPropias.EntidadNoExisteException;
import co.edu.unicauca.contratacionvri.excepciones.excepcionesPropias.ReglaNegocioException;
import co.edu.unicauca.contratacionvri.reportesireci.accesoADatos.modelos.ContratoSireciEntity;
import co.edu.unicauca.contratacionvri.reportesireci.accesoADatos.modelos.ReporteSireciContratoEntity;
import co.edu.unicauca.contratacionvri.reportesireci.accesoADatos.repositorios.ContratoSireciRepositorio;
import co.edu.unicauca.contratacionvri.reportesireci.accesoADatos.repositorios.ReporteSireciContratoRepositorio;
import co.edu.unicauca.contratacionvri.reportesireci.fachadaServicios.DTORespuesta.FilaSireciDTORespuesta;
import co.edu.unicauca.contratacionvri.reportesireci.fachadaServicios.DTORespuesta.PeriodoSireciDTORespuesta;
import co.edu.unicauca.contratacionvri.reportesireci.fachadaServicios.servicios.CalculadoraFilaSireci.Catalogos;
import co.edu.unicauca.contratacionvri.reportesireci.fachadaServicios.servicios.CalculadoraFilaSireci.Entrada;
import co.edu.unicauca.contratacionvri.reportesireci.fachadaServicios.servicios.CalculadoraFilaSireci.Resultado;

@Service
@Transactional(readOnly = true)
public class ReporteSireciServicioImpl implements IReporteSireciServicio {

    private static final ZoneId ZONA = ZoneId.of("America/Bogota");
    private static final List<String> NATURALEZAS = List.of(
            CalculadoraFilaSireci.NATURAL, CalculadoraFilaSireci.JURIDICA, CalculadoraFilaSireci.CONSORCIO_UT);
    private static final List<String> TIPOS_ADICION = List.of("VALOR", "TIEMPO", "VALOR_TIEMPO", "SIN_ADICION");

    private final ReporteSireciContratoRepositorio repositorio;
    private final ContratoSireciRepositorio contratoSireciRepositorio;
    private final ContratoRepositorio contratoRepositorio;
    private final ContratoSeguimientoRepositorio seguimientoRepositorio;
    private final ResumenContratoServicio resumenServicio;
    private final ICatalogoItemServicio catalogoServicio;
    private final GeneradorExcelSireci generadorExcel;
    private final ModelMapper mapeador;
    private final String codigoNit;

    public ReporteSireciServicioImpl(ReporteSireciContratoRepositorio repositorio,
                                     ContratoSireciRepositorio contratoSireciRepositorio,
                                     ContratoRepositorio contratoRepositorio,
                                     ContratoSeguimientoRepositorio seguimientoRepositorio,
                                     ResumenContratoServicio resumenServicio,
                                     ICatalogoItemServicio catalogoServicio,
                                     GeneradorExcelSireci generadorExcel,
                                     ModelMapper mapeador,
                                     @Value("${vri.tipo-identificacion.codigo-nit:NIT}") String codigoNit) {
        this.repositorio = repositorio;
        this.contratoSireciRepositorio = contratoSireciRepositorio;
        this.contratoRepositorio = contratoRepositorio;
        this.seguimientoRepositorio = seguimientoRepositorio;
        this.resumenServicio = resumenServicio;
        this.catalogoServicio = catalogoServicio;
        this.generadorExcel = generadorExcel;
        this.mapeador = mapeador;
        this.codigoNit = codigoNit;
    }

    @Override
    @Transactional
    public PeriodoSireciDTORespuesta generar(int anio, int mes) {
        YearMonth periodo = YearMonth.of(anio, mes);
        YearMonth actual = YearMonth.now(ZONA);
        if (periodo.isAfter(actual)) {
            throw new ReglaNegocioException("No se puede generar el reporte SIRECI de " + texto(periodo)
                    + ": es un periodo futuro (el último posible es " + texto(actual) + ")");
        }
        if (repositorio.contarPosteriores(anio, mes) > 0) {
            throw new ReglaNegocioException("Ya hay reportes SIRECI generados después de " + texto(periodo)
                    + ": solo se puede volver a generar el último periodo, para no cambiar las veces reportado de los siguientes");
        }
        repositorio.borrarPeriodo(anio, mes);

        LocalDate corte = periodo.atEndOfMonth();
        List<ContratoEntity> contratos = contratoRepositorio.buscarParaSireci(periodo.atDay(1), corte, EstadoContrato.ANULADO);
        List<Long> ids = contratos.stream().map(ContratoEntity::getId).toList();
        Map<Long, ResumenContratoDTORespuesta> resumenes = resumenServicio.resumenesAlCorte(contratos, corte);
        Map<Long, List<ContratoSeguimientoEntity>> seguimientos = ids.isEmpty() ? Map.of()
                : seguimientoRepositorio.buscarDeContratos(ids).stream()
                        .collect(Collectors.groupingBy(s -> s.getContrato().getId()));
        Map<Long, ContratoSireciEntity> sireci = contratoSireciRepositorio.findAllById(ids).stream()
                .collect(Collectors.toMap(ContratoSireciEntity::getContratoId, Function.identity()));
        Map<Long, Long> anteriores = new HashMap<>();
        if (!ids.isEmpty()) {
            repositorio.contarAnteriores(ids, anio, mes).forEach(f -> anteriores.put((Long) f[0], (Long) f[1]));
        }

        CalculadoraFilaSireci calculadora = new CalculadoraFilaSireci(catalogos(), anio, corte);
        LocalDateTime generacion = LocalDateTime.now(ZONA);
        List<ReporteSireciContratoEntity> filas = new ArrayList<>();
        List<String> advertencias = new ArrayList<>();
        int posicion = 0;
        for (ContratoEntity c : contratos) {
            Resultado resultado = calculadora.calcular(new Entrada(c, resumenes.get(c.getId()),
                    seguimientos.getOrDefault(c.getId(), List.of()), sireci.get(c.getId()),
                    anteriores.getOrDefault(c.getId(), 0L)));
            ReporteSireciContratoEntity fila = new ReporteSireciContratoEntity(c, anio, mes);
            fila.setFechaCorte(corte);
            fila.setFechaGeneracion(generacion);
            fila.setPosicion(++posicion);
            fila.setFila(resultado.fila());
            filas.add(fila);
            advertencias.addAll(resultado.advertencias());
        }
        repositorio.saveAll(filas);

        PeriodoSireciDTORespuesta r = periodo(anio, mes, corte, generacion, filas.size());
        r.setAdvertencias(advertencias);
        return r;
    }

    @Override
    public List<PeriodoSireciDTORespuesta> listarPeriodos() {
        return repositorio.periodos().stream()
                .map(f -> periodo(((Number) f[0]).intValue(), ((Number) f[1]).intValue(), (LocalDate) f[3],
                        (LocalDateTime) f[4], ((Number) f[2]).longValue()))
                .toList();
    }

    @Override
    public PeriodoSireciDTORespuesta consultar(int anio, int mes) {
        List<ReporteSireciContratoEntity> filas = filasDelPeriodo(anio, mes);
        ReporteSireciContratoEntity primera = filas.get(0);
        PeriodoSireciDTORespuesta r = periodo(anio, mes, primera.getFechaCorte(), primera.getFechaGeneracion(), filas.size());
        r.setFilas(filas.stream().map(this::aRespuesta).toList());
        return r;
    }

    @Override
    public byte[] generarExcel(int anio, int mes) {
        return generadorExcel.generar(filasDelPeriodo(anio, mes).stream().map(ReporteSireciContratoEntity::getFila).toList());
    }

    // ------------------------------------------------------------------ apoyo

    /**
     * 404 si el periodo no se ha generado. Un periodo generado sin contratos no deja filas: también
     * da 404 (no hay nada que reportar en el F5.2).
     */
    private List<ReporteSireciContratoEntity> filasDelPeriodo(int anio, int mes) {
        List<ReporteSireciContratoEntity> filas = repositorio.buscarDelPeriodo(anio, mes);
        if (filas.isEmpty()) {
            throw new EntidadNoExisteException("No hay reporte SIRECI generado para " + texto(YearMonth.of(anio, mes)));
        }
        return filas;
    }

    /** Etiquetas de NATURALEZA y TIPO_ADICION por código, y el código del NIT. 400 si falta un ítem. */
    private Catalogos catalogos() {
        Map<String, String> naturaleza = new HashMap<>();
        NATURALEZAS.forEach(c -> naturaleza.put(c, catalogoServicio.obtenerPorCodigo(CodigoCatalogo.NATURALEZA, c).getEtiqueta()));
        Map<String, String> tipoAdicion = new HashMap<>();
        TIPOS_ADICION.forEach(c -> tipoAdicion.put(c, catalogoServicio.obtenerPorCodigo(CodigoCatalogo.TIPO_ADICION, c).getEtiqueta()));
        return new Catalogos(codigoNit, naturaleza, tipoAdicion);
    }

    private static PeriodoSireciDTORespuesta periodo(int anio, int mes, LocalDate corte, LocalDateTime generacion, long contratos) {
        PeriodoSireciDTORespuesta r = new PeriodoSireciDTORespuesta();
        r.setAnio(anio);
        r.setMes(mes);
        r.setFechaCorte(corte);
        r.setFechaGeneracion(generacion);
        r.setContratos(contratos);
        return r;
    }

    private FilaSireciDTORespuesta aRespuesta(ReporteSireciContratoEntity e) {
        FilaSireciDTORespuesta r = mapeador.map(e.getFila(), FilaSireciDTORespuesta.class);
        r.setContratoId(e.getContrato().getId());
        r.setPosicion(e.getPosicion());
        return r;
    }

    /** "2026-11". */
    private static String texto(YearMonth periodo) {
        return periodo.toString();
    }
}
