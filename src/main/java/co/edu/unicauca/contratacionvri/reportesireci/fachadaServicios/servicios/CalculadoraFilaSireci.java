package co.edu.unicauca.contratacionvri.reportesireci.fachadaServicios.servicios;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.hibernate.Hibernate;

import co.edu.unicauca.contratacionvri.catalogo.accesoADatos.modelos.CatalogoItemEntity;
import co.edu.unicauca.contratacionvri.comun.utilidades.DigitoVerificacionDian;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.ContratoEntity;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.ContratoPresupuestoEntity;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.ContratoSeguimientoEntity;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.RolSeguimiento;
import co.edu.unicauca.contratacionvri.contrato.fachadaServicios.DTORespuesta.ResumenContratoDTORespuesta;
import co.edu.unicauca.contratacionvri.ordenador.accesoADatos.modelos.OrdenadorGastoEntity;
import co.edu.unicauca.contratacionvri.reportesireci.accesoADatos.modelos.ContratoSireciEntity;
import co.edu.unicauca.contratacionvri.reportesireci.accesoADatos.modelos.FilaF52;
import co.edu.unicauca.contratacionvri.reportesireci.accesoADatos.modelos.IdentificacionSireci;
import co.edu.unicauca.contratacionvri.tercero.accesoADatos.modelos.PersonaJuridicaEntity;
import co.edu.unicauca.contratacionvri.tercero.accesoADatos.modelos.TerceroEntity;

/**
 * Arma la fila del formulario F5.2 de un contrato a partir de sus datos, ya cargados. No consulta la
 * base (el servicio le entrega todo), para poder probar cada columna por separado.
 *
 * <ul>
 *   <li>A: número del contrato; si es de un año anterior al del reporte, con prefijo "AN25-".</li>
 *   <li>F: veces reportado = las previas al sistema + los periodos anteriores generados + este.</li>
 *   <li>R, Y, AE, M: DV con el algoritmo DIAN para NIT, cédula y RUT (el SIRECI lo pide también para
 *       cédulas). Se calcula al generar y no se guarda en el tercero.</li>
 *   <li>V a AG: el interventor y el supervisor vigentes a la fecha de corte (o el último antes de ella);
 *       si no hay, "5 NO SE TIENE ESTE TIPO DE SEGUIMIENTO EN EL CONTRATO".</li>
 *   <li>AK a AM: solo las adiciones con fecha hasta el corte.</li>
 *   <li>AN y AP: el inicio y la liquidación solo si ocurrieron hasta el corte; si son posteriores, vacíos.</li>
 *   <li>AO: fecha de terminación pactada; si el abogado no la ha registrado, la sugerida (meses de 30
 *       días) y un aviso. Es una fecha planeada: se reporta aunque sea posterior al corte.</li>
 *   <li>AQ a AT: avances a la fecha de corte, con los pagos hasta el corte.</li>
 * </ul>
 * El resumen que recibe debe estar calculado al corte ({@code ResumenContratoServicio.resumenesAlCorte}),
 * para que el reporte de un mes salga igual sin importar el día en que se genere.
 */
public final class CalculadoraFilaSireci {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String CEDULA = "CC";
    private static final String RUT = "RUT";
    private static final String CEDULA_EXTRANJERIA = "CE";
    /** Códigos del catálogo NATURALEZA. */
    static final String NATURAL = "NATURAL";
    static final String JURIDICA = "JURIDICA";
    static final String CONSORCIO_UT = "CONSORCIO_UT";

    /**
     * Lo que la calculadora necesita de los catálogos: el código mnemónico del NIT y las etiquetas de
     * NATURALEZA y TIPO_ADICION por código ("JURIDICA" → "2 PERSONA JURÍDICA").
     */
    public record Catalogos(String codigoNit, Map<String, String> naturaleza, Map<String, String> tipoAdicion) {
    }

    /** Datos de un contrato para su fila. {@code sireci} puede ser nulo (el contrato aún no tiene datos SIRECI). */
    public record Entrada(ContratoEntity contrato, ResumenContratoDTORespuesta resumen,
                          List<ContratoSeguimientoEntity> seguimientos, ContratoSireciEntity sireci,
                          long vecesAnteriores) {
    }

    public record Resultado(FilaF52 fila, List<String> advertencias) {
    }

    private final Catalogos catalogos;
    private final int anioReporte;
    private final LocalDate corte;

    public CalculadoraFilaSireci(Catalogos catalogos, int anioReporte, LocalDate corte) {
        this.catalogos = catalogos;
        this.anioReporte = anioReporte;
        this.corte = corte;
    }

    public Resultado calcular(Entrada e) {
        ContratoEntity c = e.contrato();
        ContratoPresupuestoEntity pr = c.getPresupuesto();
        ResumenContratoDTORespuesta r = e.resumen();
        List<String> avisos = new ArrayList<>();
        FilaF52 f = new FilaF52();

        f.setNumeroContrato(numeroReportado(c, anioReporte));
        f.setFechaSuscripcion(c.getFechaSuscripcion());
        OrdenadorGastoEntity o = c.getOrdenadorGasto();
        if (o != null) {
            f.setOrdenadorNombre(o.getTercero().getNombreCompleto());
            f.setOrdenadorCedula(o.getTercero().getNumeroDocumento());
            f.setOrdenadorCargo(o.getCargo());
        }
        int previas = e.sireci() == null ? 0 : e.sireci().getVecesReportadoPrevias();
        f.setVecesReportado(Math.toIntExact(previas + e.vecesAnteriores() + 1));
        f.setClaseContrato(c.getClaseContrato() == null ? null : c.getClaseContrato().getEtiqueta());
        f.setOtraClase(c.getOtraClase());
        f.setObjeto(c.getObjeto());
        f.setValorInicial(c.getValorInicial());

        f.setRecursosDeConvenio(Boolean.TRUE.equals(pr.getRecursosDeConvenio()));
        if (Boolean.TRUE.equals(pr.getRecursosDeConvenio()) && pr.getEntidadFinanciadora() != null) {
            IdentificacionSireci entidad = identificacion(pr.getEntidadFinanciadora());
            f.setEntidadNit(entidad.getNit() != null ? entidad.getNit() : entidad.getCedulaRut());
            f.setEntidadDv(entidad.getDv());
        }

        if (c.getContratista() != null) {
            f.setContratistaNaturaleza(catalogos.naturaleza().get(naturaleza(c.getContratista())));
            f.setContratista(identificacion(c.getContratista()));
        } else {
            f.setContratista(new IdentificacionSireci());
        }

        f.setTipoSeguimiento(etiqueta(c.getTipoSeguimiento()));
        f.setInterventor(seguimiento(e.seguimientos(), RolSeguimiento.INTERVENTOR));
        f.setSupervisor(seguimiento(e.seguimientos(), RolSeguimiento.SUPERVISOR));

        f.setPlazoDias(c.getPlazoDias());
        f.setTipoAnticipo(etiqueta(pr.getTipoAnticipo()));
        f.setValorAnticipo(pr.getTipoAnticipo() == null ? null : cero(pr.getValorAnticipo()));
        f.setTipoAdicion(catalogos.tipoAdicion().get(r.getTipoAdicion()));
        f.setAdicionesValor(cero(r.getAdicionesValor()));
        f.setAdicionesDias(r.getAdicionesDias() == null ? 0 : r.getAdicionesDias());

        f.setFechaInicio(hastaElCorte(c.getFechaInicio()));
        f.setFechaTerminacion(c.getFechaTerminacionPactada());
        if (c.getFechaTerminacionPactada() == null && r.getFechaTerminacionPactadaSugerida() != null) {
            f.setFechaTerminacion(r.getFechaTerminacionPactadaSugerida());
            avisos.add("El contrato " + c.getNumero() + " no tiene fecha de terminación pactada: se reportó la sugerida ("
                    + r.getFechaTerminacionPactadaSugerida().format(FECHA) + "), contada con meses de 30 días");
        }
        f.setFechaLiquidacion(hastaElCorte(c.getFechaActaFinal()));

        f.setAvanceFisicoProgramado(r.getAvanceFisicoProgramado());
        f.setAvanceFisicoReal(r.getAvanceFisicoReal());
        f.setAvancePresupuestalProgramado(r.getAvancePresupuestalProgramado());
        f.setAvancePresupuestalReal(r.getAvancePresupuestalReal());

        f.setObservaciones(e.sireci() == null ? null : e.sireci().getObservacionesSireci());
        return new Resultado(f, avisos);
    }

    /**
     * "6.1-17.13/023", o "AN25-6.1-17.13/023" si el contrato es de 2025 y el reporte de un año posterior.
     * Un contrato migrado con número heredado se reporta exactamente con ese número, sin prefijo: así lo
     * conoce la Contraloría.
     */
    public static String numeroReportado(ContratoEntity c, int anioReporte) {
        if (c.getNumeroHeredado() != null) {
            return c.getNumeroHeredado();
        }
        if (c.getAnio() < anioReporte) {
            return "AN" + String.format("%02d", c.getAnio() % 100) + "-" + c.getNumero();
        }
        return c.getNumero();
    }

    /** Código del catálogo NATURALEZA del tercero: natural, jurídica o consorcio / unión temporal. */
    static String naturaleza(TerceroEntity tercero) {
        Object real = Hibernate.unproxy(tercero);
        if (real instanceof PersonaJuridicaEntity juridica) {
            return Boolean.TRUE.equals(juridica.getEsConsorcioUnionTemporal()) ? CONSORCIO_UT : JURIDICA;
        }
        return NATURAL;
    }

    /** Tipo de documento, número en la columna de su tipo, DV y nombre. */
    IdentificacionSireci identificacion(TerceroEntity t) {
        IdentificacionSireci i = new IdentificacionSireci();
        CatalogoItemEntity tipo = t.getTipoIdentificacion();
        String codigo = tipo.getCodigo();
        String numero = t.getNumeroDocumento();
        i.setTipoIdentificacion(tipo.getEtiqueta());
        i.setNombre(t.getNombreCompleto());
        if (catalogos.codigoNit().equals(codigo)) {
            i.setNit(numero);
            i.setDv(t.getDv() != null ? t.getDv() : dv(numero));
        } else if (CEDULA_EXTRANJERIA.equals(codigo)) {
            i.setCedulaExtranjeria(numero);
        } else {
            // Cédula, RUT (y cualquier otro tipo numérico): columna "cédula o RUT", con DV.
            i.setCedulaRut(numero);
            i.setDv(CEDULA.equals(codigo) || RUT.equals(codigo) ? dv(numero) : null);
        }
        return i;
    }

    /**
     * El interventor o supervisor que se reporta: el vigente a la fecha de corte; si ya no hay uno
     * vigente, el último designado antes del corte; si no hay ninguno, el texto "5 NO SE TIENE...".
     */
    IdentificacionSireci seguimiento(List<ContratoSeguimientoEntity> seguimientos, RolSeguimiento rol) {
        List<ContratoSeguimientoEntity> delRol = seguimientos.stream()
                .filter(s -> s.getRol() == rol && !s.getDesde().isAfter(corte))
                .toList();
        Comparator<ContratoSeguimientoEntity> porInicio = Comparator.comparing(ContratoSeguimientoEntity::getDesde)
                .thenComparing(ContratoSeguimientoEntity::getId);
        Optional<ContratoSeguimientoEntity> elegido = delRol.stream().filter(s -> s.estaVigenteEn(corte)).max(porInicio);
        if (elegido.isEmpty()) {
            elegido = delRol.stream().max(porInicio);
        }
        return elegido.map(s -> identificacion(s.getTercero())).orElseGet(IdentificacionSireci::sinSeguimiento);
    }

    /** La fecha de un hecho si ocurrió hasta el corte; si es posterior, aún no había pasado: nula. */
    private LocalDate hastaElCorte(LocalDate fecha) {
        return fecha == null || fecha.isAfter(corte) ? null : fecha;
    }

    private static String dv(String numero) {
        return DigitoVerificacionDian.esNitValido(numero) ? String.valueOf(DigitoVerificacionDian.calcular(numero)) : null;
    }

    private static String etiqueta(CatalogoItemEntity item) {
        return item == null ? null : item.getEtiqueta();
    }

    private static BigDecimal cero(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO : valor;
    }
}
