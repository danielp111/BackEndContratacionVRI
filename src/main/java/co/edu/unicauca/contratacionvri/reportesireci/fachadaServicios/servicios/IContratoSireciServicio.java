package co.edu.unicauca.contratacionvri.reportesireci.fachadaServicios.servicios;

import co.edu.unicauca.contratacionvri.reportesireci.fachadaServicios.DTOPeticion.ContratoSireciDTOPeticion;
import co.edu.unicauca.contratacionvri.reportesireci.fachadaServicios.DTORespuesta.ContratoSireciDTORespuesta;

/** Datos del contrato que solo pide el SIRECI (contrato_sireci). Un abogado solo ve y edita los de sus contratos. */
public interface IContratoSireciServicio {

    ContratoSireciDTORespuesta consultar(Long contratoId);

    /** Crea o actualiza los datos. 400 si el contrato está anulado. */
    ContratoSireciDTORespuesta actualizar(Long contratoId, ContratoSireciDTOPeticion peticion);
}
