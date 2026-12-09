package co.edu.unicauca.contratacionvri.contrato.fachadaServicios.DTORespuesta;

import java.time.LocalDate;

/**
 * Póliza del contrato. Tipo de garantía y riesgos asegurados son opcionales (nulos si no se registraron);
 * las etiquetas traen el código del SIRECI: "1 PÓLIZA", "2 CUMPLIMIENTO".
 */
public record PolizaDTORespuesta(Long id, String numero, Long aseguradoraId, String aseguradoraNombre, LocalDate vigenciaHasta,
        Long tipoGarantiaId, String tipoGarantiaEtiqueta, Long riesgoAseguradoId, String riesgoAseguradoEtiqueta) {
}
