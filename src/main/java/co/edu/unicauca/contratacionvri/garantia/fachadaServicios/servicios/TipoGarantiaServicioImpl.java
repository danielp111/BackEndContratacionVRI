package co.edu.unicauca.contratacionvri.garantia.fachadaServicios.servicios;

import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.edu.unicauca.contratacionvri.excepciones.excepcionesPropias.EntidadNoExisteException;
import co.edu.unicauca.contratacionvri.excepciones.excepcionesPropias.ReglaNegocioException;
import co.edu.unicauca.contratacionvri.garantia.accesoADatos.modelos.TipoGarantiaEntity;
import co.edu.unicauca.contratacionvri.garantia.accesoADatos.repositorios.TipoGarantiaRepositorio;
import co.edu.unicauca.contratacionvri.garantia.fachadaServicios.DTORespuesta.TipoGarantiaDTORespuesta;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TipoGarantiaServicioImpl implements ITipoGarantiaServicio {

    private final TipoGarantiaRepositorio repositorio;

    @Override
    public List<TipoGarantiaDTORespuesta> listar() {
        return repositorio.findAllByOrderByCodigo().stream().map(TipoGarantiaServicioImpl::aRespuesta).toList();
    }

    @Override
    public TipoGarantiaDTORespuesta consultarPorId(Long id) {
        return aRespuesta(repositorio.findById(id).orElseThrow(() ->
                new EntidadNoExisteException("No existe un tipo de garantía con id " + id)));
    }

    @Override
    public TipoGarantiaEntity obtenerTipoGarantiaValido(Long id, TipoGarantiaEntity actual) {
        if (id == null) {
            return null;
        }
        if (actual != null && Objects.equals(actual.getId(), id)) {
            return actual;
        }
        return repositorio.findById(id).orElseThrow(() ->
                new ReglaNegocioException("El tipo de garantía con id " + id + " no existe", "tipoGarantiaId"));
    }

    private static TipoGarantiaDTORespuesta aRespuesta(TipoGarantiaEntity t) {
        return new TipoGarantiaDTORespuesta(t.getId(), t.getCodigo(), t.getNombre(), t.getEtiqueta());
    }
}
