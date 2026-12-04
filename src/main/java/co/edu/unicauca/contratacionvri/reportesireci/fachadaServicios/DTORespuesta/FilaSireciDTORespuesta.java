package co.edu.unicauca.contratacionvri.reportesireci.fachadaServicios.DTORespuesta;

import java.math.BigDecimal;
import java.time.LocalDate;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Una fila del formulario F5.2 (columnas A a AU) tal como quedó en el reporte del periodo. */
@Getter
@Setter
@NoArgsConstructor
public class FilaSireciDTORespuesta {

    private Long contratoId;
    private Integer posicion;

    private String numeroContrato;
    private LocalDate fechaSuscripcion;
    private String ordenadorNombre;
    private String ordenadorCedula;
    private String ordenadorCargo;
    private Integer vecesReportado;
    /** "45 CUARENTA Y CINCO VECES". */
    private String vecesReportadoTexto;
    private String claseContrato;
    private String otraClase;
    private String objeto;
    private BigDecimal valorInicial;
    private Boolean recursosDeConvenio;
    /** "1 SI" o "2 NO". */
    private String recursosDeConvenioTexto;
    private String entidadNit;
    private String entidadDv;
    private String entidadDvTexto;
    private String contratistaNaturaleza;
    private IdentificacionSireciDTORespuesta contratista;
    private String tipoSeguimiento;
    private IdentificacionSireciDTORespuesta interventor;
    private IdentificacionSireciDTORespuesta supervisor;
    private Integer plazoDias;
    private String tipoAnticipo;
    private BigDecimal valorAnticipo;
    private String tipoAdicion;
    private BigDecimal adicionesValor;
    private Integer adicionesDias;
    private LocalDate fechaInicio;
    /** Fecha de terminación pactada (columna AO). */
    private LocalDate fechaTerminacion;
    private LocalDate fechaLiquidacion;
    private BigDecimal avanceFisicoProgramado;
    private BigDecimal avanceFisicoReal;
    private BigDecimal avancePresupuestalProgramado;
    private BigDecimal avancePresupuestalReal;
    private String observaciones;
}
