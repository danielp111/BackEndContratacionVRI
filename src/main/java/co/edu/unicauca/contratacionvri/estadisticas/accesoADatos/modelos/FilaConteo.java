package co.edu.unicauca.contratacionvri.estadisticas.accesoADatos.modelos;

/**
 * Fila de un conteo agrupado (proyección de una consulta nativa): el id y el nombre de lo que se
 * agrupa (fuente de financiación, proyecto) y la cantidad de contratos. Los alias de la consulta
 * deben llamarse id, nombre y cantidad.
 */
public interface FilaConteo {

    Long getId();

    String getNombre();

    Long getCantidad();
}
