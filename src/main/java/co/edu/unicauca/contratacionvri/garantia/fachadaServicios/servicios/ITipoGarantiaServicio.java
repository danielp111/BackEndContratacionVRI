package co.edu.unicauca.contratacionvri.garantia.fachadaServicios.servicios;

import java.util.List;

import co.edu.unicauca.contratacionvri.garantia.accesoADatos.modelos.TipoGarantiaEntity;
import co.edu.unicauca.contratacionvri.garantia.fachadaServicios.DTORespuesta.TipoGarantiaDTORespuesta;

/** Tipos de garantía del SIRECI: lista oficial de solo lectura. */
public interface ITipoGarantiaServicio {

    /** Los 6 tipos, por código. */
    List<TipoGarantiaDTORespuesta> listar();

    /** 404 si no existe. */
    TipoGarantiaDTORespuesta consultarPorId(Long id);

    /**
     * Para las pólizas: null si {@code id} es null; {@code actual} si no cambia; si cambia, el tipo
     * con ese id (400 si no existe).
     */
    TipoGarantiaEntity obtenerTipoGarantiaValido(Long id, TipoGarantiaEntity actual);
}
