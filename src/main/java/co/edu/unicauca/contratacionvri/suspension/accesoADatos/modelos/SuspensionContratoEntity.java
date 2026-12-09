package co.edu.unicauca.contratacionvri.suspension.accesoADatos.modelos;

import java.time.LocalDate;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import co.edu.unicauca.contratacionvri.comun.accesoADatos.EntidadAuditable;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.ContratoEntity;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.EstadoContrato;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Periodo en que el contrato está suspendido (ambas fechas incluidas). Mientras la fecha de hoy cae
 * en el periodo, el contrato está SUSPENDIDO y no admite cambios salvo el otrosí. Quién y cuándo la
 * registró: {@code creado_por} y {@code creado_en} de EntidadAuditable.
 */
@Entity
@Table(name = "suspension_contrato",
        indexes = @Index(name = "ix_suspension_contrato_periodo", columnList = "contrato_id, fecha_inicio"))
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SuspensionContratoEntity extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "contrato_id", nullable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_suspension_contrato_contrato"))
    @Setter(AccessLevel.NONE)
    private ContratoEntity contrato;

    @Column(name = "fecha_inicio", nullable = false)
    private LocalDate fechaInicio;

    @Column(name = "fecha_fin", nullable = false)
    private LocalDate fechaFin;

    @Column(name = "motivo", length = 390)
    private String motivo;

    /** Estado del contrato al empezar la suspensión; lo llena el sistema y a él vuelve al terminar. */
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "estado_anterior", length = 20)
    private EstadoContrato estadoAnterior;

    public SuspensionContratoEntity(ContratoEntity contrato) {
        this.contrato = contrato;
    }

    /** ¿Cubre la fecha? Ambos extremos se incluyen. */
    public boolean cubre(LocalDate fecha) {
        return !fecha.isBefore(fechaInicio) && !fecha.isAfter(fechaFin);
    }
}
