package co.edu.unicauca.contratacionvri.reportesireci.fachadaServicios.servicios;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.edu.unicauca.contratacionvri.suspension.fachadaServicios.servicios.IVerificadorSuspension;
import co.edu.unicauca.contratacionvri.comun.utilidades.Textos;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.ContratoEntity;
import co.edu.unicauca.contratacionvri.contrato.fachadaServicios.servicios.IContratoServicio;
import co.edu.unicauca.contratacionvri.excepciones.excepcionesPropias.ReglaNegocioException;
import co.edu.unicauca.contratacionvri.reportesireci.accesoADatos.modelos.ContratoSireciEntity;
import co.edu.unicauca.contratacionvri.reportesireci.accesoADatos.repositorios.ContratoSireciRepositorio;
import co.edu.unicauca.contratacionvri.reportesireci.accesoADatos.repositorios.ReporteSireciContratoRepositorio;
import co.edu.unicauca.contratacionvri.reportesireci.fachadaServicios.DTOPeticion.ContratoSireciDTOPeticion;
import co.edu.unicauca.contratacionvri.reportesireci.fachadaServicios.DTORespuesta.ContratoSireciDTORespuesta;
import lombok.RequiredArgsConstructor;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ContratoSireciServicioImpl implements IContratoSireciServicio {

    private final ContratoSireciRepositorio repositorio;
    private final ReporteSireciContratoRepositorio reporteRepositorio;
    private final IContratoServicio contratoServicio;
    private final IVerificadorSuspension suspensiones;

    @Override
    public ContratoSireciDTORespuesta consultar(Long contratoId) {
        ContratoEntity contrato = contratoServicio.obtenerContratoAccesible(contratoId);
        return aRespuesta(contrato, repositorio.findById(contratoId).orElse(null));
    }

    @Override
    @Transactional
    public ContratoSireciDTORespuesta actualizar(Long contratoId, ContratoSireciDTOPeticion peticion) {
        ContratoEntity contrato = contratoServicio.obtenerContratoAccesible(contratoId);
        if (contrato.estaAnulado()) {
            throw new ReglaNegocioException("El contrato " + contrato.getNumero() + " está anulado y no se puede modificar");
        }
        suspensiones.verificarNoSuspendido(contrato);
        ContratoSireciEntity sireci = repositorio.findById(contratoId).orElseGet(() -> new ContratoSireciEntity(contrato));
        sireci.setObservacionesSireci(Textos.limpiar(peticion.getObservacionesSireci()));
        sireci.setVecesReportadoPrevias(peticion.getVecesReportadoPrevias() == null ? 0 : peticion.getVecesReportadoPrevias());
        return aRespuesta(contrato, repositorio.save(sireci));
    }

    private ContratoSireciDTORespuesta aRespuesta(ContratoEntity contrato, ContratoSireciEntity sireci) {
        ContratoSireciDTORespuesta r = new ContratoSireciDTORespuesta();
        r.setContratoId(contrato.getId());
        r.setNumero(contrato.getNumero());
        r.setObservacionesSireci(sireci == null ? null : sireci.getObservacionesSireci());
        r.setVecesReportadoPrevias(sireci == null ? 0 : sireci.getVecesReportadoPrevias());
        r.setVecesReportadoEnSistema(reporteRepositorio.countByContratoId(contrato.getId()));
        return r;
    }
}
