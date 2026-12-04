package co.edu.unicauca.contratacionvri.contrato.controladores;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import co.edu.unicauca.contratacionvri.contrato.fachadaServicios.DTORespuesta.PendientesPorTipoDTORespuesta;
import co.edu.unicauca.contratacionvri.contrato.fachadaServicios.servicios.IContratoObservacionServicio;
import lombok.RequiredArgsConstructor;

/**
 * Observaciones pendientes de todos los contratos, agrupadas (pantalla de inicio).
 *
 * <pre>
 * GET /api/contratos/observaciones-pendientes/por-tipo   [{tipoContratoId, tipoContratoNombre, serieCodigo, pendientes, contratos}]
 * </pre>
 *
 * Solo los tipos con alguna pendiente, más pendientes primero. El abogado recibe solo las de sus contratos.
 */
@RestController
@RequestMapping("/api/contratos/observaciones-pendientes")
@RequiredArgsConstructor
public class ObservacionesPendientesRestController {

    private final IContratoObservacionServicio servicio;

    @GetMapping("/por-tipo")
    public ResponseEntity<List<PendientesPorTipoDTORespuesta>> porTipo() {
        return ResponseEntity.ok(servicio.pendientesPorTipo());
    }
}
