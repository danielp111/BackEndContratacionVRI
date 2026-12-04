package co.edu.unicauca.contratacionvri.reportesireci.accesoADatos.repositorios;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import co.edu.unicauca.contratacionvri.reportesireci.accesoADatos.modelos.ContratoSireciEntity;

@Repository
public interface ContratoSireciRepositorio extends JpaRepository<ContratoSireciEntity, Long> {
}
