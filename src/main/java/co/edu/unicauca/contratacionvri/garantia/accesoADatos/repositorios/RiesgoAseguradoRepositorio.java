package co.edu.unicauca.contratacionvri.garantia.accesoADatos.repositorios;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import co.edu.unicauca.contratacionvri.garantia.accesoADatos.modelos.RiesgoAseguradoEntity;

public interface RiesgoAseguradoRepositorio extends JpaRepository<RiesgoAseguradoEntity, Long> {

    /** Los que se pueden escoger: todos menos el código indicado (99999998), por código. */
    List<RiesgoAseguradoEntity> findAllByCodigoNotOrderByCodigo(Integer codigoExcluido);
}
