package co.edu.unicauca.contratacionvri.contrato.accesoADatos.repositorios;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;

import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.ContratoEntity;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.ContratoObservacionEntity;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.EstadoContrato;
import co.edu.unicauca.contratacionvri.tercero.accesoADatos.modelos.TerceroEntity;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import lombok.Builder;

/**
 * Consulta dinámica de los listados de contratos. Cada criterio nulo se ignora. Los textos llegan
 * limpios y con los comodines de LIKE ya escapados con '!'.
 */
public final class ContratoEspecificaciones {

    private static final char ESCAPE = '!';

    private ContratoEspecificaciones() {
    }

    /** Criterios ya interpretados por el servicio (el número separado en serie y consecutivo). */
    @Builder
    public record Criterios(
            String serieCodigo,
            Integer consecutivo,
            /** Texto del número, ya escapado para LIKE: también busca por parte del número heredado. */
            String numeroHeredado,
            Integer anio,
            EstadoContrato estado,
            Long tipoContratoId,
            Long claseContratoId,
            Long responsableId,
            String contratista,
            /**
             * Parte del objeto o del número heredado, ya escapada para LIKE. El buscador del listado
             * envía aquí lo que no empieza por un dígito, y los números heredados tienen formatos libres
             * ("CONV-07 de 2015").
             */
            String texto,
            LocalDate inicioDesde,
            LocalDate inicioHasta,
            LocalDate terminacionDesde,
            LocalDate terminacionHasta,
            Boolean conObservaciones) {
    }

    public static Specification<ContratoEntity> de(Criterios c) {
        return (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            igual(p, cb, root.get("anio"), c.anio());
            igual(p, cb, root.get("estado"), c.estado());
            numero(p, cb, root, c);
            igual(p, cb, root.get("tipoContrato").get("id"), c.tipoContratoId());
            igual(p, cb, root.get("claseContrato").get("id"), c.claseContratoId());
            igual(p, cb, root.get("responsable").get("id"), c.responsableId());
            if (c.contratista() != null) {
                Join<ContratoEntity, TerceroEntity> t = root.join("contratista", JoinType.INNER);
                p.add(cb.or(
                        cb.like(t.get("numeroDocumento"), c.contratista() + "%", ESCAPE),
                        cb.like(cb.lower(t.get("nombreCompleto")), "%" + c.contratista().toLowerCase(Locale.ROOT) + "%", ESCAPE)));
            }
            if (c.texto() != null) {
                // Un contrato sin número heredado (columna nula) solo coincide por el objeto.
                String patron = "%" + c.texto().toLowerCase(Locale.ROOT) + "%";
                p.add(cb.or(
                        cb.like(cb.lower(root.get("objeto")), patron, ESCAPE),
                        cb.like(cb.lower(root.get("numeroHeredado")), patron, ESCAPE)));
            }
            rango(p, cb, root.get("fechaInicio"), c.inicioDesde(), c.inicioHasta());
            rango(p, cb, root.get("fechaTerminacion"), c.terminacionDesde(), c.terminacionHasta());
            if (c.conObservaciones() != null) {
                Subquery<Long> pendientes = query.subquery(Long.class);
                Root<ContratoObservacionEntity> o = pendientes.from(ContratoObservacionEntity.class);
                pendientes.select(o.get("id")).where(cb.equal(o.get("contrato"), root), cb.isFalse(o.get("resuelta")));
                p.add(c.conObservaciones() ? cb.exists(pendientes) : cb.not(cb.exists(pendientes)));
            }
            return cb.and(p.toArray(Predicate[]::new));
        };
    }

    /**
     * El número: la serie y el consecutivo del sistema o, en los contratos migrados, parte del número
     * heredado ("11 de 2015"). Cualquiera de los dos basta.
     */
    private static void numero(List<Predicate> p, CriteriaBuilder cb, Root<ContratoEntity> root, Criterios c) {
        List<Predicate> delSistema = new ArrayList<>();
        igual(delSistema, cb, root.get("consecutivo"), c.consecutivo());
        if (c.serieCodigo() != null) {
            delSistema.add(cb.equal(cb.lower(root.get("serie").get("codigo")), c.serieCodigo().toLowerCase(Locale.ROOT)));
        }
        if (c.numeroHeredado() == null) {
            p.addAll(delSistema);
            return;
        }
        Predicate heredado = cb.like(cb.lower(root.get("numeroHeredado")),
                "%" + c.numeroHeredado().toLowerCase(Locale.ROOT) + "%", ESCAPE);
        p.add(delSistema.isEmpty() ? heredado : cb.or(cb.and(delSistema.toArray(Predicate[]::new)), heredado));
    }

    private static void igual(List<Predicate> p, CriteriaBuilder cb, Path<?> campo, Object valor) {
        if (valor != null) {
            p.add(cb.equal(campo, valor));
        }
    }

    private static void rango(List<Predicate> p, CriteriaBuilder cb, Path<LocalDate> campo, LocalDate desde, LocalDate hasta) {
        if (desde != null) {
            p.add(cb.greaterThanOrEqualTo(campo, desde));
        }
        if (hasta != null) {
            p.add(cb.lessThanOrEqualTo(campo, hasta));
        }
    }
}
