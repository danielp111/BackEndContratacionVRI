package co.edu.unicauca.contratacionvri.estadisticas.accesoADatos.modelos;

import java.time.LocalDate;

/**
 * Contrato con una fecha dentro de un rango (proyección de una consulta nativa): alias id, serie,
 * consecutivo, anio, estado, objeto, contratista y fecha.
 */
public interface FilaContratoFecha {

    Long getId();

    String getSerie();

    Integer getConsecutivo();

    Integer getAnio();

    String getEstado();

    String getObjeto();

    /** Nombre completo del contratista, o nulo si aún no tiene. */
    String getContratista();

    LocalDate getFecha();
}
