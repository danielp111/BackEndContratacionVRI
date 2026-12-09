package co.edu.unicauca.contratacionvri.garantia.accesoADatos.repositorios;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import co.edu.unicauca.contratacionvri.garantia.accesoADatos.modelos.TipoGarantiaEntity;

public interface TipoGarantiaRepositorio extends JpaRepository<TipoGarantiaEntity, Long> {

    List<TipoGarantiaEntity> findAllByOrderByCodigo();
}
