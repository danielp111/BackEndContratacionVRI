package co.edu.unicauca.contratacionvri.contrato.fachadaServicios.servicios;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.edu.unicauca.contratacionvri.comun.utilidades.Textos;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.ContratoCdpEntity;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.ContratoEntity;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.ContratoRpEntity;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.DocumentoPresupuestalEntity;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.repositorios.ContratoCdpRepositorio;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.repositorios.ContratoRpRepositorio;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.repositorios.DocumentoPresupuestalRepositorio;
import co.edu.unicauca.contratacionvri.contrato.fachadaServicios.DTOPeticion.DocumentoPresupuestalDTOPeticion;
import co.edu.unicauca.contratacionvri.contrato.fachadaServicios.DTORespuesta.DocumentoPresupuestalDTORespuesta;
import co.edu.unicauca.contratacionvri.excepciones.excepcionesPropias.EntidadNoExisteException;
import co.edu.unicauca.contratacionvri.excepciones.excepcionesPropias.EntidadYaExisteException;
import co.edu.unicauca.contratacionvri.excepciones.excepcionesPropias.ReglaNegocioException;
import lombok.RequiredArgsConstructor;

/**
 * CDP y RP del contrato. El número es único por contrato; se guarda en mayúsculas. La suscripción
 * exige al menos un CDP y el inicio al menos un RP (los valida {@code ContratoServicioImpl}).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DocumentoPresupuestalServicio {

    private final ContratoCdpRepositorio cdpRepositorio;
    private final ContratoRpRepositorio rpRepositorio;
    private final ContratoDetalleSoporte soporte;

    public List<DocumentoPresupuestalDTORespuesta> listar(TipoDocumentoPresupuestal tipo, Long contratoId) {
        soporte.contrato(contratoId);
        return repositorio(tipo).findByContratoIdOrderByIdAsc(contratoId).stream()
                .map(d -> aRespuesta(d, List.of())).toList();
    }

    @Transactional
    public DocumentoPresupuestalDTORespuesta crear(TipoDocumentoPresupuestal tipo, Long contratoId, DocumentoPresupuestalDTOPeticion p) {
        ContratoEntity contrato = soporte.contratoEditable(contratoId);
        String numero = Textos.limpiarMayusculas(p.getNumero());
        if (repositorio(tipo).existsByContratoIdAndNumero(contratoId, numero)) {
            throw repetido(tipo, contrato, numero);
        }
        DocumentoPresupuestalEntity d = tipo == TipoDocumentoPresupuestal.CDP
                ? new ContratoCdpEntity(contrato) : new ContratoRpEntity(contrato);
        asignar(d, numero, p);
        repositorio(tipo).save(d);
        return aRespuesta(d, advertencias(tipo, contrato));
    }

    @Transactional
    public DocumentoPresupuestalDTORespuesta actualizar(TipoDocumentoPresupuestal tipo, Long contratoId, Long id,
                                                        DocumentoPresupuestalDTOPeticion p) {
        ContratoEntity contrato = soporte.contratoEditable(contratoId);
        DocumentoPresupuestalEntity d = buscar(tipo, contratoId, id);
        String numero = Textos.limpiarMayusculas(p.getNumero());
        if (repositorio(tipo).existsByContratoIdAndNumeroAndIdNot(contratoId, numero, id)) {
            throw repetido(tipo, contrato, numero);
        }
        asignar(d, numero, p);
        repositorio(tipo).save(d);
        return aRespuesta(d, advertencias(tipo, contrato));
    }

    /**
     * No se borra el último CDP de un contrato suscrito ni el último RP de uno con fecha de inicio:
     * la suscripción exige el CDP y el inicio exige el RP. Se puede registrar otro y luego borrar este.
     */
    @Transactional
    public void eliminar(TipoDocumentoPresupuestal tipo, Long contratoId, Long id) {
        ContratoEntity contrato = soporte.contratoEditable(contratoId);
        DocumentoPresupuestalEntity d = buscar(tipo, contratoId, id);
        boolean exigido = tipo == TipoDocumentoPresupuestal.CDP
                ? contrato.getFechaSuscripcion() != null : contrato.getFechaInicio() != null;
        if (exigido && repositorio(tipo).countByContratoId(contratoId) <= 1) {
            String momento = tipo == TipoDocumentoPresupuestal.CDP ? "ya está suscrito" : "ya tiene fecha de inicio";
            throw new ReglaNegocioException("No se puede borrar " + tipo.getNombre() + " " + d.getNumero()
                    + ": es el único del contrato " + contrato.getNumero() + ", que " + momento
                    + ". Registre otro antes de borrarlo");
        }
        repositorio(tipo).delete(d);
    }

    /** ¿El contrato tiene al menos un CDP (o RP)? Un contrato sin guardar no tiene ninguno. */
    public boolean tieneAlguno(TipoDocumentoPresupuestal tipo, ContratoEntity contrato) {
        return contrato.getId() != null && repositorio(tipo).existsByContratoId(contrato.getId());
    }

    private static void asignar(DocumentoPresupuestalEntity d, String numero, DocumentoPresupuestalDTOPeticion p) {
        d.setNumero(numero);
        d.setValor(p.getValor());
        d.setFecha(p.getFecha());
    }

    /**
     * Al guardar un CDP: el aviso de los CDP y, como un CDP editado puede quedar por debajo de los RP,
     * el de RP mayores que los CDP. Al guardar un RP: los avisos de los RP.
     */
    private List<String> advertencias(TipoDocumentoPresupuestal tipo, ContratoEntity contrato) {
        if (tipo == TipoDocumentoPresupuestal.RP) {
            return soporte.advertenciaRp(contrato, soporte.resumen(contrato));
        }
        List<String> avisos = new ArrayList<>(soporte.advertenciaCdp(contrato, soporte.resumen(contrato)));
        avisos.addAll(soporte.advertenciaRpSuperaCdp(contrato));
        return avisos;
    }

    private DocumentoPresupuestalEntity buscar(TipoDocumentoPresupuestal tipo, Long contratoId, Long id) {
        return repositorio(tipo).findByIdAndContratoId(id, contratoId).orElseThrow(() ->
                new EntidadNoExisteException("No existe " + tipo.getNombre() + " con id " + id + " en el contrato con id " + contratoId));
    }

    private static EntidadYaExisteException repetido(TipoDocumentoPresupuestal tipo, ContratoEntity c, String numero) {
        return new EntidadYaExisteException("El contrato " + c.getNumero() + " ya tiene " + tipo.getNombre() + " " + numero);
    }

    @SuppressWarnings("unchecked")
    private DocumentoPresupuestalRepositorio<DocumentoPresupuestalEntity> repositorio(TipoDocumentoPresupuestal tipo) {
        Object repositorio = tipo == TipoDocumentoPresupuestal.CDP ? cdpRepositorio : rpRepositorio;
        return (DocumentoPresupuestalRepositorio<DocumentoPresupuestalEntity>) repositorio;
    }

    private static DocumentoPresupuestalDTORespuesta aRespuesta(DocumentoPresupuestalEntity d, List<String> advertencias) {
        return new DocumentoPresupuestalDTORespuesta(d.getId(), d.getNumero(), d.getValor(), d.getFecha(), advertencias);
    }
}
