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
 * Combinación de riesgos asegurados según la lista del SIRECI (formulario F5.4, columna O). Cada
 * combinación es un solo valor y no se separa en riesgos individuales. Lista oficial de solo lectura:
 * se carga en data.sql con el texto exacto (abreviaturas, errores de ortografía y dobles espacios
 * incluidos) y no se edita por la API. El nombre no es único: los códigos 49 y 50, y 64 y 65, tienen
 * el mismo texto en la lista oficial.
 */
@Entity
@Table(name = "riesgo_asegurado",
        uniqueConstraints = @UniqueConstraint(name = "uk_riesgo_asegurado_codigo", columnNames = "codigo"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RiesgoAseguradoEntity extends EntidadAuditable {

    /**
     * "NO SE DILIGENCIA INFORMACIÓN PARA ESTE FORMULARIO EN ESTE PERÍODO DE REPORTE": no es un riesgo,
     * es el valor del reporte cuando no hay información. No se ofrece ni se acepta en una póliza.
     */
    public static final int CODIGO_SIN_INFORMACION = 99999998;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Código del SIRECI. No son consecutivos (1 a 26, 30, 40 a 51…): no se renumeran. */
    @Column(name = "codigo", nullable = false, updatable = false)
    private Integer codigo;

    /** Texto oficial, tal como viene en la lista del SIRECI. */
    @Column(name = "nombre", nullable = false, length = 150, updatable = false)
    private String nombre;

    public RiesgoAseguradoEntity(Integer codigo, String nombre) {
        this.codigo = codigo;
        this.nombre = nombre;
    }

    /** ¿Es el 99999998, que no se escoge para una póliza? */
    public boolean esSinInformacion() {
        return Integer.valueOf(CODIGO_SIN_INFORMACION).equals(codigo);
    }

    /** "12 SERIEDAD D LA OFERTA + CUMPLIMIENTO", el formato del SIRECI. */
    public String getEtiqueta() {
        return codigo + " " + nombre;
    }
}
