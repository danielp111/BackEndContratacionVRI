package co.edu.unicauca.contratacionvri.reportesireci.accesoADatos.modelos;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import co.edu.unicauca.contratacionvri.comun.accesoADatos.EntidadAuditable;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.ContratoEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Un contrato reportado en un periodo (año y mes) del SIRECI, con la fila del formulario F5.2 tal como
 * se generó. Contrato y periodo son únicos juntos; volver a generar el último periodo reemplaza sus filas.
 * Las filas de periodos anteriores dan la columna F (veces reportado).
 */
@Entity
@Table(name = "reporte_sireci_contrato",
        uniqueConstraints = @UniqueConstraint(name = "uk_reporte_sireci_contrato_periodo", columnNames = {"contrato_id", "anio", "mes"}),
        indexes = @Index(name = "ix_reporte_sireci_contrato_periodo", columnList = "anio, mes, posicion"))
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReporteSireciContratoEntity extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "contrato_id", nullable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_reporte_sireci_contrato_contrato"))
    @Setter(AccessLevel.NONE)
    private ContratoEntity contrato;

    @JdbcTypeCode(SqlTypes.SMALLINT)
    @Column(name = "anio", nullable = false, updatable = false)
    @Setter(AccessLevel.NONE)
    private Integer anio;

    @JdbcTypeCode(SqlTypes.TINYINT)
    @Column(name = "mes", nullable = false, updatable = false)
    @Setter(AccessLevel.NONE)
    private Integer mes;

    /** Último día del periodo: los avances programados se calculan a esta fecha. */
    @Column(name = "fecha_corte", nullable = false)
    private LocalDate fechaCorte;

    @Column(name = "fecha_generacion", nullable = false)
    private LocalDateTime fechaGeneracion;

    /** Posición de la fila en el reporte (desde 1). */
    @Column(name = "posicion", nullable = false)
    private Integer posicion;

    @Embedded
    private FilaF52 fila;

    public ReporteSireciContratoEntity(ContratoEntity contrato, int anio, int mes) {
        this.contrato = contrato;
        this.anio = anio;
        this.mes = mes;
    }
}
