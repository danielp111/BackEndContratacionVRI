package co.edu.unicauca.contratacionvri.reportesireci.controladores;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import co.edu.unicauca.contratacionvri.reportesireci.fachadaServicios.DTOPeticion.ContratoSireciDTOPeticion;
import co.edu.unicauca.contratacionvri.reportesireci.fachadaServicios.DTORespuesta.ContratoSireciDTORespuesta;
import co.edu.unicauca.contratacionvri.reportesireci.fachadaServicios.servicios.IContratoSireciServicio;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** Datos SIRECI del contrato: GET y PUT /api/contratos/{id}/sireci (observaciones de la columna AU, veces previas). */
@RestController
@RequestMapping("/api/contratos/{id}/sireci")
@RequiredArgsConstructor
public class ContratoSireciRestController {

    private final IContratoSireciServicio servicio;

    @GetMapping
    public ContratoSireciDTORespuesta consultar(@PathVariable Long id) {
        return servicio.consultar(id);
    }

    @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ContratoSireciDTORespuesta actualizar(@PathVariable Long id, @Valid @RequestBody ContratoSireciDTOPeticion peticion) {
        return servicio.actualizar(id, peticion);
    }
}
