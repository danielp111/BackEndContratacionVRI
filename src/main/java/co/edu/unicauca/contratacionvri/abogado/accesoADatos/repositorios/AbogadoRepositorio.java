package co.edu.unicauca.contratacionvri.abogado.accesoADatos.repositorios;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import co.edu.unicauca.contratacionvri.abogado.accesoADatos.modelos.AbogadoEntity;

/** Acceso a la tabla abogado en MySQL mediante Spring Data JPA. */
@Repository
public interface AbogadoRepositorio extends JpaRepository<AbogadoEntity, Long> {

    List<AbogadoEntity> findByActivoOrderByApellidosAscNombresAsc(Boolean activo);

    List<AbogadoEntity> findAllByOrderByApellidosAscNombresAsc();

    boolean existsByUsuarioId(Long usuarioId);

    /** Id del abogado de un usuario, para el inicio de sesión (el filtro de contratos es responsable_id). */
    @Query("SELECT a.id FROM AbogadoEntity a WHERE a.usuario.id = :usuarioId")
    Optional<Long> buscarIdPorUsuario(@Param("usuarioId") Long usuarioId);

    boolean existsByUsuarioIdAndIdNot(Long usuarioId, Long id);

    boolean existsByNumeroDocumento(String numeroDocumento);

    boolean existsByNumeroDocumentoAndIdNot(String numeroDocumento, Long id);
}
