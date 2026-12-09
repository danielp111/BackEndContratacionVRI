package co.edu.unicauca.contratacionvri.garantia.fachadaServicios.servicios;

import java.util.List;

import co.edu.unicauca.contratacionvri.garantia.accesoADatos.modelos.RiesgoAseguradoEntity;
import co.edu.unicauca.contratacionvri.garantia.fachadaServicios.DTORespuesta.RiesgoAseguradoDTORespuesta;

/** Combinaciones de riesgos asegurados del SIRECI: lista oficial de solo lectura. */
public interface IRiesgoAseguradoServicio {

    /** Las que se pueden escoger para una póliza, por código: todas menos la 99999998. */
    List<RiesgoAseguradoDTORespuesta> listar();

    /** 404 si no existe. Devuelve también la 99999998 (la usará el reporte). */
    RiesgoAseguradoDTORespuesta consultarPorId(Long id);

    /**
     * Para las pólizas: null si {@code id} es null; {@code actual} si no cambia; si cambia, la
     * combinación con ese id. 400 si no existe o si es la 99999998.
     */
    RiesgoAseguradoEntity obtenerRiesgoValido(Long id, RiesgoAseguradoEntity actual);
}
