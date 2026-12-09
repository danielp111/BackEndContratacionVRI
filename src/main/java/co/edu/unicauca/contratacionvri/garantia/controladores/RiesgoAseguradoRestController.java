package co.edu.unicauca.contratacionvri.garantia.controladores;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import co.edu.unicauca.contratacionvri.garantia.fachadaServicios.DTORespuesta.RiesgoAseguradoDTORespuesta;
import co.edu.unicauca.contratacionvri.garantia.fachadaServicios.servicios.IRiesgoAseguradoServicio;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;

/**
 * Combinaciones de riesgos asegurados del SIRECI, solo lectura. La lista es para el selector de las
 * pólizas y no trae la 99999998 ("no se diligencia información"); la consulta por id sí la devuelve.
 */
@RestController
@RequestMapping("/api/riesgos-asegurados")
@Validated
@RequiredArgsConstructor
public class RiesgoAseguradoRestController {

    private final IRiesgoAseguradoServicio servicio;

    @GetMapping
    public ResponseEntity<List<RiesgoAseguradoDTORespuesta>> listar() {
        return ResponseEntity.ok(servicio.listar());
    }

    @GetMapping("/{id}")
    public ResponseEntity<RiesgoAseguradoDTORespuesta> consultarPorId(
            @PathVariable @Positive(message = "El id debe ser positivo") Long id) {
        return ResponseEntity.ok(servicio.consultarPorId(id));
    }
}
