package co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import co.edu.unicauca.contratacionvri.abogado.accesoADatos.modelos.AbogadoEntity;
import co.edu.unicauca.contratacionvri.catalogo.accesoADatos.modelos.CatalogoItemEntity;
import co.edu.unicauca.contratacionvri.clasecontrato.accesoADatos.modelos.ClaseContratoEntity;
import co.edu.unicauca.contratacionvri.comun.accesoADatos.EntidadAuditable;
import co.edu.unicauca.contratacionvri.ordenador.accesoADatos.modelos.OrdenadorGastoEntity;
import co.edu.unicauca.contratacionvri.tercero.accesoADatos.modelos.TerceroEntity;
import co.edu.unicauca.contratacionvri.tipocontrato.accesoADatos.modelos.SerieDocumentalEntity;
import co.edu.unicauca.contratacionvri.tipocontrato.accesoADatos.modelos.TipoContratoEntity;
import co.edu.unicauca.contratacionvri.tipocontrato.fachadaServicios.servicios.INumeracionServicio;
import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Contrato. El número ("6.1-17.13/023") no se guarda: se arma con la serie y el consecutivo, que
 * junto con el año son únicos. Los contratos migrados con un número de formato antiguo ("11 de 2015")
 * no tienen consecutivo: guardan ese número en {@link #numeroHeredado}. Un contrato tiene uno de los
 * dos, nunca ambos. Serie, año, consecutivo, número heredado y tipo los fija la creación y no cambian.
 * El estado lo calcula el sistema a partir de las fechas; solo ANULADO es una acción explícita.
 */
@Entity
@Table(name = "contrato",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_contrato_numero", columnNames = {"serie_id", "anio", "consecutivo"}),
                @UniqueConstraint(name = "uk_contrato_numero_heredado", columnNames = "numero_heredado")
        },
        indexes = {
                @Index(name = "ix_contrato_anio_estado", columnList = "anio, estado"),
                @Index(name = "ix_contrato_responsable", columnList = "responsable_id"),
                @Index(name = "ix_contrato_contratista", columnList = "contratista_id")
        })
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ContratoEntity extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Long id;

    /** Copia de la serie del tipo al crear: hace única la numeración aunque los tipos compartan serie. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "serie_id", nullable = false, updatable = false, foreignKey = @ForeignKey(name = "fk_contrato_serie"))
    @Setter(AccessLevel.NONE)
    private SerieDocumentalEntity serie;

    @JdbcTypeCode(SqlTypes.SMALLINT)
    @Column(name = "anio", nullable = false, updatable = false)
    @Setter(AccessLevel.NONE)
    private Integer anio;

    /** Nulo en los contratos migrados con número heredado. */
    @Column(name = "consecutivo", updatable = false)
    @Setter(AccessLevel.NONE)
    private Integer consecutivo;

    /**
     * Número original de un contrato o convenio migrado cuyo número no sigue el formato serie/NNN
     * ("11 de 2015", "6.1-18.1/001-2024"). Se reporta tal cual en el SIRECI. Único cuando tiene valor.
     */
    @Column(name = "numero_heredado", length = 60, updatable = false)
    @Setter(AccessLevel.NONE)
    private String numeroHeredado;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tipo_contrato_id", nullable = false, updatable = false, foreignKey = @ForeignKey(name = "fk_contrato_tipo"))
    @Setter(AccessLevel.NONE)
    private TipoContratoEntity tipoContrato;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "estado", nullable = false, length = 20)
    @Setter(AccessLevel.NONE)
    private EstadoContrato estado = EstadoContrato.EN_TRAMITE;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "responsable_id", nullable = false, foreignKey = @ForeignKey(name = "fk_contrato_responsable"))
    private AbogadoEntity responsable;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "clase_contrato_id", foreignKey = @ForeignKey(name = "fk_contrato_clase"))
    private ClaseContratoEntity claseContrato;

    /** Solo si la clase es 30 OTROS. */
    @Column(name = "otra_clase", length = 150)
    private String otraClase;

    @Column(name = "objeto", nullable = false, length = 390)
    private String objeto;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "contratista_id", foreignKey = @ForeignKey(name = "fk_contrato_contratista"))
    private TerceroEntity contratista;

    /** El periodo del ordenador (no la persona): fija el cargo con el que firmó. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ordenador_gasto_id", foreignKey = @ForeignKey(name = "fk_contrato_ordenador"))
    private OrdenadorGastoEntity ordenadorGasto;

    /** Ítem del catálogo TIPO_SEGUIMIENTO. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tipo_seguimiento_id", foreignKey = @ForeignKey(name = "fk_contrato_tipo_seguimiento"))
    private CatalogoItemEntity tipoSeguimiento;

    @Column(name = "valor_sin_iva", precision = 18, scale = 2)
    private BigDecimal valorSinIva;

    @Column(name = "iva", precision = 18, scale = 2)
    private BigDecimal iva;

    @Column(name = "plazo_dias")
    private Integer plazoDias;

    /** Número de pagos pactados: los pagos 1 a N serán obligatorios. */
    @Column(name = "numero_pagos")
    private Integer numeroPagos;

    @Column(name = "fecha_suscripcion")
    private LocalDate fechaSuscripcion;

    @Column(name = "fecha_inicio")
    private LocalDate fechaInicio;

    @Column(name = "fecha_terminacion")
    private LocalDate fechaTerminacion;

    /**
     * Fecha en que termina el contrato según lo pactado (acta de inicio y prórrogas); la escribe el
     * abogado. Es la que pide el SIRECI (columna AO del F5.2), distinta de la fecha real de
     * terminación. El resumen sugiere un valor contado en meses comerciales de 30 días.
     */
    @Column(name = "fecha_terminacion_pactada")
    private LocalDate fechaTerminacionPactada;

    @Column(name = "fecha_acta_final")
    private LocalDate fechaActaFinal;

    @Column(name = "motivo_anulacion", length = 390)
    @Setter(AccessLevel.NONE)
    private String motivoAnulacion;

    @Column(name = "fecha_anulacion")
    @Setter(AccessLevel.NONE)
    private LocalDate fechaAnulacion;

    /** 1:1, se crea junto con el contrato. */
    @OneToOne(mappedBy = "contrato", cascade = CascadeType.ALL, optional = false)
    @Setter(AccessLevel.NONE)
    private ContratoPresupuestoEntity presupuesto;

    /**
     * Contrato nuevo, en trámite y con su presupuesto vacío. El consecutivo se asigna al final de la
     * creación ({@link #asignarConsecutivo}), para tener bloqueado el consecutivo el menor tiempo posible.
     */
    public ContratoEntity(TipoContratoEntity tipoContrato, SerieDocumentalEntity serie, Integer anio) {
        this.tipoContrato = tipoContrato;
        this.serie = serie;
        this.anio = anio;
        this.presupuesto = new ContratoPresupuestoEntity(this);
    }

    /** Solo al crear: el número no cambia después. */
    public void asignarConsecutivo(int consecutivo) {
        if (this.consecutivo != null || this.numeroHeredado != null) {
            throw new IllegalStateException("El contrato " + getNumero() + " ya tiene número");
        }
        this.consecutivo = consecutivo;
    }

    /** Solo al crear un contrato migrado: el número heredado no cambia después y excluye el consecutivo. */
    public void asignarNumeroHeredado(String numeroHeredado) {
        if (this.consecutivo != null || this.numeroHeredado != null) {
            throw new IllegalStateException("El contrato " + getNumero() + " ya tiene número");
        }
        this.numeroHeredado = numeroHeredado;
    }

    /** "6.1-17.13/023", o el número heredado si lo tiene ("11 de 2015"). */
    public String getNumero() {
        if (numeroHeredado != null) {
            return numeroHeredado;
        }
        return consecutivo == null ? serie.getCodigo() + "/(sin número)"
                : INumeracionServicio.formatear(serie.getCodigo(), consecutivo);
    }

    /** Valor inicial = valor sin IVA + IVA. Nulo mientras no haya valor sin IVA. */
    public BigDecimal getValorInicial() {
        if (valorSinIva == null) {
            return null;
        }
        return valorSinIva.add(iva == null ? BigDecimal.ZERO : iva);
    }

    public boolean estaAnulado() {
        return estado == EstadoContrato.ANULADO;
    }

    public boolean estaSuspendido() {
        return estado == EstadoContrato.SUSPENDIDO;
    }

    /**
     * Recalcula el estado a partir de las fechas que ya llegaron: una fecha registrada a futuro (p. ej. la
     * terminación el 20 de diciembre) cuenta desde ese día, y hasta entonces el contrato sigue en el
     * estado anterior; la tarea diaria lo cambia cuando llega. Un contrato anulado queda anulado, y uno
     * suspendido sigue suspendido: ese estado lo quita el dominio de suspensiones al terminar el periodo.
     *
     * @return verdadero si el estado cambió
     */
    public boolean recalcularEstado(LocalDate hoy) {
        if (estaAnulado() || estaSuspendido()) {
            return false;
        }
        EstadoContrato antes = estado;
        estado = estadoSegunFechas(hoy);
        return estado != antes;
    }

    /** El estado que dicen las fechas que ya llegaron (sin mirar anulación ni suspensiones). */
    public EstadoContrato estadoSegunFechas(LocalDate hoy) {
        if (llego(fechaActaFinal, hoy)) {
            return EstadoContrato.LIQUIDADO;
        } else if (llego(fechaTerminacion, hoy)) {
            return EstadoContrato.TERMINADO;
        } else if (llego(fechaInicio, hoy)) {
            return EstadoContrato.EN_EJECUCION;
        } else if (llego(fechaSuscripcion, hoy)) {
            return EstadoContrato.SUSCRITO;
        }
        return EstadoContrato.EN_TRAMITE;
    }

    private static boolean llego(LocalDate fecha, LocalDate hoy) {
        return fecha != null && !fecha.isAfter(hoy);
    }

    /** Suspende el contrato y devuelve el estado que tenía, para restaurarlo al terminar la suspensión. */
    public EstadoContrato suspender() {
        EstadoContrato anterior = estado;
        this.estado = EstadoContrato.SUSPENDIDO;
        return anterior;
    }

    /**
     * Termina la suspensión: vuelve al estado anterior (o, si no se conoce, a EN_EJECUCION) y luego al
     * que dicen las fechas de hoy, por si en la suspensión llegó alguna (durante ella no se registran).
     */
    public void reanudar(EstadoContrato anterior, LocalDate hoy) {
        if (!estaSuspendido()) {
            return;
        }
        this.estado = anterior != null && anterior != EstadoContrato.SUSPENDIDO ? anterior : EstadoContrato.EN_EJECUCION;
        recalcularEstado(hoy);
    }

    /** Anula el contrato. El servicio valida antes que esté en trámite. */
    public void anular(String motivo, LocalDate fecha) {
        this.estado = EstadoContrato.ANULADO;
        this.motivoAnulacion = motivo;
        this.fechaAnulacion = fecha;
    }
}
