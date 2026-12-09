package co.edu.unicauca.contratacionvri.estadisticas.accesoADatos.modelos;

/** Fila del conteo por estado (proyección de una consulta nativa): alias estado y cantidad. */
public interface FilaConteoEstado {

    String getEstado();

    Long getCantidad();
}
