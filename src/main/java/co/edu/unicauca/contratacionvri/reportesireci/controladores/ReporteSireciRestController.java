package co.edu.unicauca.contratacionvri.reportesireci.controladores;

import java.util.List;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import co.edu.unicauca.contratacionvri.reportesireci.fachadaServicios.DTORespuesta.PeriodoSireciDTORespuesta;
import co.edu.unicauca.contratacionvri.reportesireci.fachadaServicios.servicios.IReporteSireciServicio;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;

/**
 * Reporte SIRECI, formulario 424 F5.2 "Gestión contractual", por periodo (año y mes).
 *
 * <pre>
 * POST /api/reportes-sireci/{anio}/{mes}         genera (o vuelve a generar el último) y guarda las filas
 * GET  /api/reportes-sireci                      periodos generados
 * GET  /api/reportes-sireci/{anio}/{mes}         el periodo con sus filas (JSON)
 * GET  /api/reportes-sireci/{anio}/{mes}/excel   el formulario en Excel, hecho con JasperReports
 * </pre>
 */
@RestController
@RequestMapping("/api/reportes-sireci")
@Validated
@RequiredArgsConstructor
public class ReporteSireciRestController {

    static final MediaType XLSX = MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final IReporteSireciServicio servicio;

    @PostMapping("/{anio}/{mes}")
    public PeriodoSireciDTORespuesta generar(@PathVariable @Min(value = 2000, message = "El año debe estar entre 2000 y 2100")
                                             @Max(value = 2100, message = "El año debe estar entre 2000 y 2100") int anio,
                                             @PathVariable @Min(value = 1, message = "El mes debe estar entre 1 y 12")
                                             @Max(value = 12, message = "El mes debe estar entre 1 y 12") int mes) {
        return servicio.generar(anio, mes);
    }

    @GetMapping
    public List<PeriodoSireciDTORespuesta> listarPeriodos() {
        return servicio.listarPeriodos();
    }

    @GetMapping("/{anio}/{mes}")
    public PeriodoSireciDTORespuesta consultar(@PathVariable int anio, @PathVariable int mes) {
        return servicio.consultar(anio, mes);
    }

    /** Descarga "SIRECI-F5.2-2026-11.xlsx". */
    @GetMapping("/{anio}/{mes}/excel")
    public ResponseEntity<byte[]> descargarExcel(@PathVariable int anio, @PathVariable int mes) {
        byte[] excel = servicio.generarExcel(anio, mes);
        String nombre = String.format("SIRECI-F5.2-%d-%02d.xlsx", anio, mes);
        return ResponseEntity.ok()
                .contentType(XLSX)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(nombre).build().toString())
                .body(excel);
    }
}
