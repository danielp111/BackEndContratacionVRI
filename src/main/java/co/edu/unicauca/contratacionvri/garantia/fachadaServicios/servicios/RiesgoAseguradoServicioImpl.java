package co.edu.unicauca.contratacionvri.garantia.fachadaServicios.servicios;

import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.edu.unicauca.contratacionvri.excepciones.excepcionesPropias.EntidadNoExisteException;
import co.edu.unicauca.contratacionvri.excepciones.excepcionesPropias.ReglaNegocioException;
import co.edu.unicauca.contratacionvri.garantia.accesoADatos.modelos.RiesgoAseguradoEntity;
import co.edu.unicauca.contratacionvri.garantia.accesoADatos.repositorios.RiesgoAseguradoRepositorio;
import co.edu.unicauca.contratacionvri.garantia.fachadaServicios.DTORespuesta.RiesgoAseguradoDTORespuesta;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RiesgoAseguradoServicioImpl implements IRiesgoAseguradoServicio {

    private static final String CAMPO = "riesgoAseguradoId";

    private final RiesgoAseguradoRepositorio repositorio;

    @Override
    public List<RiesgoAseguradoDTORespuesta> listar() {
        return repositorio.findAllByCodigoNotOrderByCodigo(RiesgoAseguradoEntity.CODIGO_SIN_INFORMACION).stream()
                .map(RiesgoAseguradoServicioImpl::aRespuesta).toList();
    }

    @Override
    public RiesgoAseguradoDTORespuesta consultarPorId(Long id) {
        return aRespuesta(repositorio.findById(id).orElseThrow(() ->
                new EntidadNoExisteException("No existe una combinación de riesgos asegurados con id " + id)));
    }

    @Override
    public RiesgoAseguradoEntity obtenerRiesgoValido(Long id, RiesgoAseguradoEntity actual) {
        if (id == null) {
            return null;
        }
        if (actual != null && Objects.equals(actual.getId(), id)) {
            return actual;
        }
        RiesgoAseguradoEntity riesgo = repositorio.findById(id).orElseThrow(() ->
                new ReglaNegocioException("La combinación de riesgos asegurados con id " + id + " no existe", CAMPO));
        if (riesgo.esSinInformacion()) {
            throw new ReglaNegocioException("'" + riesgo.getEtiqueta()
                    + "' no es un riesgo: solo se usa en el reporte cuando no hay información", CAMPO);
        }
        return riesgo;
    }

    private static RiesgoAseguradoDTORespuesta aRespuesta(RiesgoAseguradoEntity r) {
        return new RiesgoAseguradoDTORespuesta(r.getId(), r.getCodigo(), r.getNombre(), r.getEtiqueta());
    }
}
