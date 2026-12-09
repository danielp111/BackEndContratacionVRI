package co.edu.unicauca.contratacionvri.garantia.fachadaServicios.DTORespuesta;

/** Tipo de garantía del SIRECI; {@code etiqueta} = "1 PÓLIZA". */
public record TipoGarantiaDTORespuesta(Long id, Integer codigo, String nombre, String etiqueta) {
}
