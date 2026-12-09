package co.edu.unicauca.contratacionvri.suspension.controladores;

import java.net.URI;
import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import co.edu.unicauca.contratacionvri.suspension.fachadaServicios.DTOPeticion.SuspensionDTOPeticion;
import co.edu.unicauca.contratacionvri.suspension.fachadaServicios.DTORespuesta.SuspensionDTORespuesta;
import co.edu.unicauca.contratacionvri.suspension.fachadaServicios.servicios.ISuspensionServicio;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;

/**
 * Suspensiones del contrato, bajo /api/contratos/{contratoId}. Leer: todos los roles; escribir: el
 * ADMIN y el abogado responsable (regla de /api/contratos/** y ControlAccesoContratos).
 */
@RestController
@RequestMapping("/api/contratos/{contratoId}/suspensiones")
@Validated
@RequiredArgsConstructor
public class SuspensionRestController {

    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;
    private static final String ID_CONTRATO = "El id del contrato debe ser positivo";
    private static final String ID_SUSPENSION = "El id de la suspensión debe ser positivo";

    private final ISuspensionServicio servicio;

    @GetMapping
    public ResponseEntity<List<SuspensionDTORespuesta>> listar(
            @PathVariable @Positive(message = ID_CONTRATO) Long contratoId) {
        return ResponseEntity.ok(servicio.listar(contratoId));
    }

    @PostMapping(consumes = JSON)
    public ResponseEntity<SuspensionDTORespuesta> crear(
            @PathVariable @Positive(message = ID_CONTRATO) Long contratoId,
            @Valid @RequestBody SuspensionDTOPeticion peticion) {
        SuspensionDTORespuesta creada = servicio.crear(contratoId, peticion);
        URI ubicacion = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(creada.id()).toUri();
        return ResponseEntity.created(ubicacion).body(creada);
    }

    @PutMapping(path = "/{suspensionId}", consumes = JSON)
    public ResponseEntity<SuspensionDTORespuesta> actualizar(
            @PathVariable @Positive(message = ID_CONTRATO) Long contratoId,
            @PathVariable @Positive(message = ID_SUSPENSION) Long suspensionId,
            @Valid @RequestBody SuspensionDTOPeticion peticion) {
        return ResponseEntity.ok(servicio.actualizar(contratoId, suspensionId, peticion));
    }

    @DeleteMapping("/{suspensionId}")
    public ResponseEntity<Void> eliminar(
            @PathVariable @Positive(message = ID_CONTRATO) Long contratoId,
            @PathVariable @Positive(message = ID_SUSPENSION) Long suspensionId) {
        servicio.eliminar(contratoId, suspensionId);
        return ResponseEntity.noContent().build();
    }
}
