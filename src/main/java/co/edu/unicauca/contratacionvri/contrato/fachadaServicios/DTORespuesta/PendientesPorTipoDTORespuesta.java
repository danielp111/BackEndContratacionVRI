package co.edu.unicauca.contratacionvri.contrato.fachadaServicios.DTORespuesta;

/**
 * Observaciones pendientes de un tipo de contrato: cuántas hay y en cuántos contratos (para el
 * inicio). {@code serieCodigo} es la serie documental del tipo ("6.1-17.13").
 */
public record PendientesPorTipoDTORespuesta(long tipoContratoId, String tipoContratoNombre, String serieCodigo,
                                            long pendientes, long contratos) {
}
