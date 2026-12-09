package co.edu.unicauca.contratacionvri.estadisticas.controladores;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import co.edu.unicauca.contratacionvri.estadisticas.fachadaServicios.DTORespuesta.ConteoDTORespuesta;
import co.edu.unicauca.contratacionvri.estadisticas.fachadaServicios.DTORespuesta.ConteoPorEstadoDTORespuesta;
import co.edu.unicauca.contratacionvri.estadisticas.fachadaServicios.DTORespuesta.ConteoPorFechaDTORespuesta;
import co.edu.unicauca.contratacionvri.estadisticas.fachadaServicios.DTORespuesta.ConteoPorFuenteDTORespuesta;
import co.edu.unicauca.contratacionvri.estadisticas.fachadaServicios.DTORespuesta.ConteoPorProyectoDTORespuesta;
import co.edu.unicauca.contratacionvri.estadisticas.fachadaServicios.servicios.IEstadisticaServicio;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;

/**
 * Estadísticas de contratos, solo lectura, para ADMIN, ABOGADO y VICERRECTOR (la regla general de
 * GET /api/** de ConfiguracionSeguridad). No cuentan los anulados. Fechas en formato AAAA-MM-DD; los
 * rangos incluyen ambos extremos. {@code anio} (opcional) filtra por la vigencia del contrato.
 */
@RestController
@RequestMapping("/api/estadisticas/contratos")
@Validated
@RequiredArgsConstructor
public class EstadisticaRestController {

    private static final String ANIO_INVALIDO = "El año debe estar entre 2000 y 2100";

    private final IEstadisticaServicio servicio;

    /** GET /api/estadisticas/contratos/por-fuente-financiacion?anio=2026 */
    @GetMapping("/por-fuente-financiacion")
    public ResponseEntity<ConteoPorFuenteDTORespuesta> porFuenteFinanciacion(
            @RequestParam(required = false) @Min(value = 2000, message = ANIO_INVALIDO)
            @Max(value = 2100, message = ANIO_INVALIDO) Integer anio) {
        return ResponseEntity.ok(servicio.contarPorFuenteFinanciacion(anio));
    }

    /** GET /api/estadisticas/contratos/por-estado?suscripcionDesde=2026-01-01&suscripcionHasta=2026-03-31 */
    @GetMapping("/por-estado")
    public ResponseEntity<ConteoPorEstadoDTORespuesta> porEstado(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate suscripcionDesde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate suscripcionHasta) {
        return ResponseEntity.ok(servicio.contarPorEstado(suscripcionDesde, suscripcionHasta));
    }

    /** GET /api/estadisticas/contratos/por-proyecto?anio=2026 */
    @GetMapping("/por-proyecto")
    public ResponseEntity<ConteoPorProyectoDTORespuesta> porProyecto(
            @RequestParam(required = false) @Min(value = 2000, message = ANIO_INVALIDO)
            @Max(value = 2100, message = ANIO_INVALIDO) Integer anio) {
        return ResponseEntity.ok(servicio.contarPorProyecto(anio));
    }

    /** GET /api/estadisticas/contratos/por-proyecto/5019?anio=2026 */
    @GetMapping("/por-proyecto/{idProyecto}")
    public ResponseEntity<ConteoDTORespuesta> deProyecto(
            @PathVariable @Positive(message = "El código del proyecto debe ser positivo") Integer idProyecto,
            @RequestParam(required = false) @Min(value = 2000, message = ANIO_INVALIDO)
            @Max(value = 2100, message = ANIO_INVALIDO) Integer anio) {
        return ResponseEntity.ok(servicio.contarDeProyecto(idProyecto, anio));
    }

    /** GET /api/estadisticas/contratos/por-terminacion-pactada?desde=2026-01-01&hasta=2026-12-31 */
    @GetMapping("/por-terminacion-pactada")
    public ResponseEntity<ConteoPorFechaDTORespuesta> porTerminacionPactada(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return ResponseEntity.ok(servicio.contarPorTerminacionPactada(desde, hasta));
    }

    /** GET /api/estadisticas/contratos/por-terminacion?desde=2026-01-01&hasta=2026-12-31 */
    @GetMapping("/por-terminacion")
    public ResponseEntity<ConteoPorFechaDTORespuesta> porTerminacion(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return ResponseEntity.ok(servicio.contarPorTerminacion(desde, hasta));
    }
}
