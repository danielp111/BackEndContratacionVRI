package co.edu.unicauca.contratacionvri.garantia.controladores;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import co.edu.unicauca.contratacionvri.garantia.fachadaServicios.DTORespuesta.TipoGarantiaDTORespuesta;
import co.edu.unicauca.contratacionvri.garantia.fachadaServicios.servicios.ITipoGarantiaServicio;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;

/** Tipos de garantía del SIRECI, solo lectura (para el selector de las pólizas). */
@RestController
@RequestMapping("/api/tipos-garantia")
@Validated
@RequiredArgsConstructor
public class TipoGarantiaRestController {

    private final ITipoGarantiaServicio servicio;

    @GetMapping
    public ResponseEntity<List<TipoGarantiaDTORespuesta>> listar() {
        return ResponseEntity.ok(servicio.listar());
    }

    @GetMapping("/{id}")
    public ResponseEntity<TipoGarantiaDTORespuesta> consultarPorId(
            @PathVariable @Positive(message = "El id debe ser positivo") Long id) {
        return ResponseEntity.ok(servicio.consultarPorId(id));
    }
}
