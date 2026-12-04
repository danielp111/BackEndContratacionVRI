package co.edu.unicauca.contratacionvri.reportesireci.accesoADatos.modelos;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Identificación de una persona tal como la pide el formulario F5.2: tipo de documento con su código
 * SIRECI, el número en la columna que corresponde al tipo (cédula o RUT, NIT o cédula de extranjería),
 * el DV y el nombre. Se usa para el contratista (columnas O a T), el interventor (V a AA) y el
 * supervisor (AB a AG). Sin interventor o supervisor, el tipo es {@link #SIN_SEGUIMIENTO} y el resto va vacío.
 */
@Embeddable
@Getter
@Setter
@NoArgsConstructor
public class IdentificacionSireci {

    /** Texto fijo del SIRECI cuando el contrato no tiene interventor o supervisor. */
    public static final String SIN_SEGUIMIENTO = "5 NO SE TIENE ESTE TIPO DE SEGUIMIENTO EN EL CONTRATO";

    /** "3 CÉDULA DE CIUDADANÍA". */
    @Column(length = 150)
    private String tipoIdentificacion;

    @Column(length = 20)
    private String cedulaRut;

    @Column(length = 20)
    private String nit;

    /** Dígito de verificación DIAN, calculado también para cédula y RUT. */
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 1)
    private String dv;

    @Column(length = 20)
    private String cedulaExtranjeria;

    @Column(length = 200)
    private String nombre;

    public static IdentificacionSireci sinSeguimiento() {
        IdentificacionSireci i = new IdentificacionSireci();
        i.setTipoIdentificacion(SIN_SEGUIMIENTO);
        return i;
    }

    /** "2 DV 1": el DV con el código de la lista del SIRECI (DV + 1). Nulo sin DV. */
    public String getDvTexto() {
        return FilaF52.textoDv(dv);
    }
}
