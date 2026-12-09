package co.edu.unicauca.contratacionvri.garantia.accesoADatos.modelos;

import co.edu.unicauca.contratacionvri.comun.accesoADatos.EntidadAuditable;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Tipo de garantía según la lista del SIRECI (formulario F5.4, columna N). Lista oficial de solo
 * lectura: se carga en data.sql y no se edita por la API, porque el SIRECI compara el texto completo.
 */
@Entity
@Table(name = "tipo_garantia",
        uniqueConstraints = @UniqueConstraint(name = "uk_tipo_garantia_codigo", columnNames = "codigo"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TipoGarantiaEntity extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Código del SIRECI (1 a 6). */
    @Column(name = "codigo", nullable = false, updatable = false)
    private Integer codigo;

    /** Texto oficial, tal como viene en la lista del SIRECI. */
    @Column(name = "nombre", nullable = false, length = 150, updatable = false)
    private String nombre;

    public TipoGarantiaEntity(Integer codigo, String nombre) {
        this.codigo = codigo;
        this.nombre = nombre;
    }

    /** "1 PÓLIZA", el formato del SIRECI. */
    public String getEtiqueta() {
        return codigo + " " + nombre;
    }
}
