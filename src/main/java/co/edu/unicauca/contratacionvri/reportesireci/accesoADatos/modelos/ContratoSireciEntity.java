package co.edu.unicauca.contratacionvri.reportesireci.accesoADatos.modelos;

import co.edu.unicauca.contratacionvri.comun.accesoADatos.EntidadAuditable;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.ContratoEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Datos del contrato que solo pide el SIRECI (1:1, la llave es el id del contrato). Se crea la primera
 * vez que se guardan. Por ahora tiene lo que usa el formulario F5.2; el resto de campos previstos en
 * CLAUDE.md (régimen, derivadas, moneda...) se agregan cuando la VRI confirme sus valores.
 */
@Entity
@Table(name = "contrato_sireci")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ContratoSireciEntity extends EntidadAuditable {

    @Id
    @Column(name = "contrato_id")
    @Setter(AccessLevel.NONE)
    private Long contratoId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "contrato_id", foreignKey = @ForeignKey(name = "fk_contrato_sireci_contrato"))
    @Setter(AccessLevel.NONE)
    private ContratoEntity contrato;

    /** Columna AU del F5.2. Distintas de contrato_observacion, que son notas internas por campo. */
    @Column(name = "observaciones_sireci", length = 390)
    private String observacionesSireci;

    /**
     * Veces que el contrato se reportó al SIRECI antes de existir este sistema (contratos migrados del
     * Excel). La columna F suma estas y los periodos generados aquí.
     */
    @Column(name = "veces_reportado_previas", nullable = false)
    private Integer vecesReportadoPrevias = 0;

    public ContratoSireciEntity(ContratoEntity contrato) {
        this.contrato = contrato;
    }
}
