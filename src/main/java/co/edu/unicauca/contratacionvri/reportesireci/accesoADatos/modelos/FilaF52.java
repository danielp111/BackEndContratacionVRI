package co.edu.unicauca.contratacionvri.reportesireci.accesoADatos.modelos;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import co.edu.unicauca.contratacionvri.comun.utilidades.NumeroEnLetras;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Embedded;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Una fila del formulario 424 F5.2 "Gestión contractual" del SIRECI (columnas A a AU), tal como se
 * reportó. Se guarda en reporte_sireci_contrato para que el reporte de un periodo se pueda volver a
 * descargar igual aunque después cambien los datos del contrato. Los textos con código ("1 SI",
 * "45 CUARENTA Y CINCO VECES", "2 DV 1") se arman en los getters {@code get...Texto()} que usa la
 * plantilla de JasperReports; en la base van los valores sin formato.
 */
@Embeddable
@Getter
@Setter
@NoArgsConstructor
public class FilaF52 {

    /** A. "6.1-17.13/023"; con prefijo "AN25-" si el contrato es de un año anterior al del reporte. */
    @Column(name = "numero_reportado", nullable = false, length = 40)
    private String numeroContrato;

    /** B. */
    @Column(name = "fecha_suscripcion")
    private LocalDate fechaSuscripcion;

    /** C, D y E: el periodo de ordenador del gasto del contrato. */
    @Column(name = "ordenador_nombre", length = 200)
    private String ordenadorNombre;

    @Column(name = "ordenador_cedula", length = 20)
    private String ordenadorCedula;

    @Column(name = "ordenador_cargo", length = 120)
    private String ordenadorCargo;

    /** F. Veces que el contrato se ha reportado, contando este periodo. */
    @Column(name = "veces_reportado", nullable = false)
    private Integer vecesReportado;

    /** G. "23 PRESTACIÓN DE SERVICIOS". */
    @Column(name = "clase_contrato", length = 150)
    private String claseContrato;

    /** H. Solo con la clase 30 OTROS. */
    @Column(name = "otra_clase", length = 150)
    private String otraClase;

    /** I. */
    @Column(name = "objeto", length = 390)
    private String objeto;

    /** J. Valor sin IVA + IVA. */
    @Column(name = "valor_inicial", precision = 18, scale = 2)
    private BigDecimal valorInicial;

    /** K. ¿Recursos de contrato o convenio interadministrativo? */
    @Column(name = "recursos_de_convenio")
    private Boolean recursosDeConvenio;

    /** L y M: entidad de donde provienen los recursos (solo si K es SI). */
    @Column(name = "entidad_nit", length = 20)
    private String entidadNit;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "entidad_dv", length = 1)
    private String entidadDv;

    /** N. "1 PERSONA NATURAL", "2 PERSONA JURÍDICA" o "3 P JURÍDICA - UNIÓN TEMPORAL o CONSORCIO". */
    @Column(name = "contratista_naturaleza", length = 150)
    private String contratistaNaturaleza;

    /** O a T. */
    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "tipoIdentificacion", column = @Column(name = "contratista_tipo_identificacion", length = 150)),
            @AttributeOverride(name = "cedulaRut", column = @Column(name = "contratista_cedula_rut", length = 20)),
            @AttributeOverride(name = "nit", column = @Column(name = "contratista_nit", length = 20)),
            @AttributeOverride(name = "dv", column = @Column(name = "contratista_dv", length = 1)),
            @AttributeOverride(name = "cedulaExtranjeria", column = @Column(name = "contratista_cedula_extranjeria", length = 20)),
            @AttributeOverride(name = "nombre", column = @Column(name = "contratista_nombre", length = 200))
    })
    private IdentificacionSireci contratista;

    /** U. "2 SUPERVISOR". */
    @Column(name = "tipo_seguimiento", length = 150)
    private String tipoSeguimiento;

    /** V a AA. */
    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "tipoIdentificacion", column = @Column(name = "interventor_tipo_identificacion", length = 150)),
            @AttributeOverride(name = "cedulaRut", column = @Column(name = "interventor_cedula_rut", length = 20)),
            @AttributeOverride(name = "nit", column = @Column(name = "interventor_nit", length = 20)),
            @AttributeOverride(name = "dv", column = @Column(name = "interventor_dv", length = 1)),
            @AttributeOverride(name = "cedulaExtranjeria", column = @Column(name = "interventor_cedula_extranjeria", length = 20)),
            @AttributeOverride(name = "nombre", column = @Column(name = "interventor_nombre", length = 200))
    })
    private IdentificacionSireci interventor;

    /** AB a AG. */
    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "tipoIdentificacion", column = @Column(name = "supervisor_tipo_identificacion", length = 150)),
            @AttributeOverride(name = "cedulaRut", column = @Column(name = "supervisor_cedula_rut", length = 20)),
            @AttributeOverride(name = "nit", column = @Column(name = "supervisor_nit", length = 20)),
            @AttributeOverride(name = "dv", column = @Column(name = "supervisor_dv", length = 1)),
            @AttributeOverride(name = "cedulaExtranjeria", column = @Column(name = "supervisor_cedula_extranjeria", length = 20)),
            @AttributeOverride(name = "nombre", column = @Column(name = "supervisor_nombre", length = 200))
    })
    private IdentificacionSireci supervisor;

    /** AH. Plazo inicial en días (las prórrogas van en AM). */
    @Column(name = "plazo_dias")
    private Integer plazoDias;

    /** AI y AJ. */
    @Column(name = "tipo_anticipo", length = 150)
    private String tipoAnticipo;

    @Column(name = "valor_anticipo", precision = 18, scale = 2)
    private BigDecimal valorAnticipo;

    /** AK, AL y AM. */
    @Column(name = "tipo_adicion", length = 150)
    private String tipoAdicion;

    @Column(name = "adiciones_valor", precision = 18, scale = 2)
    private BigDecimal adicionesValor;

    @Column(name = "adiciones_dias")
    private Integer adicionesDias;

    /** AN. */
    @Column(name = "fecha_inicio")
    private LocalDate fechaInicio;

    /** AO. La fecha de terminación pactada (o la sugerida si el abogado no la ha registrado). */
    @Column(name = "fecha_terminacion")
    private LocalDate fechaTerminacion;

    /** AP. Fecha del acta final o de liquidación. */
    @Column(name = "fecha_liquidacion")
    private LocalDate fechaLiquidacion;

    /** AQ a AT, calculados a la fecha de corte. */
    @Column(name = "avance_fisico_programado", precision = 5, scale = 2)
    private BigDecimal avanceFisicoProgramado;

    @Column(name = "avance_fisico_real", precision = 5, scale = 2)
    private BigDecimal avanceFisicoReal;

    @Column(name = "avance_presupuestal_programado", precision = 5, scale = 2)
    private BigDecimal avancePresupuestalProgramado;

    @Column(name = "avance_presupuestal_real", precision = 5, scale = 2)
    private BigDecimal avancePresupuestalReal;

    /** AU. Las observaciones para el SIRECI (contrato_sireci.observaciones_sireci). */
    @Column(name = "observaciones", length = 390)
    private String observaciones;

    // ------------------------------------------------------------------ textos del formulario

    /** F. "1 PRIMER VEZ", "45 CUARENTA Y CINCO VECES". */
    public String getVecesReportadoTexto() {
        return NumeroEnLetras.vecesSireci(vecesReportado);
    }

    /** K. "1 SI" o "2 NO". */
    public String getRecursosDeConvenioTexto() {
        return Boolean.TRUE.equals(recursosDeConvenio) ? "1 SI" : "2 NO";
    }

    /** M. "2 DV 1". */
    public String getEntidadDvTexto() {
        return textoDv(entidadDv);
    }

    /** El DV con el código de la lista del SIRECI: el código es el DV + 1 ("1 DV 0" a "10 DV 9"). */
    static String textoDv(String dv) {
        if (dv == null || dv.isBlank()) {
            return null;
        }
        return (Integer.parseInt(dv) + 1) + " DV " + dv;
    }
}
