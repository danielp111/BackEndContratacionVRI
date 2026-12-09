package co.edu.unicauca.contratacionvri.estadisticas.accesoADatos.modelos;

import java.time.LocalDate;

/**
 * Contrato con una fecha dentro de un rango (proyección de una consulta nativa): alias id, serie,
 * consecutivo, anio, estado, objeto, contratista y fecha.
 */
public interface FilaContratoFecha {

    Long getId();

    String getSerie();

    /** Nulo en los contratos migrados con número heredado. */
    Integer getConsecutivo();

    /** Número original de un contrato migrado con formato antiguo; nulo en los demás. */
    String getHeredado();

    Integer getAnio();

    String getEstado();

    String getObjeto();

    /** Nombre completo del contratista, o nulo si aún no tiene. */
    String getContratista();

    LocalDate getFecha();
}
