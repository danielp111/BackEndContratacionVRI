package co.edu.unicauca.contratacionvri.contrato.fachadaServicios.servicios;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

import co.edu.unicauca.contratacionvri.suspension.fachadaServicios.servicios.IVerificadorSuspension;
import co.edu.unicauca.contratacionvri.comun.utilidades.Textos;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.ContratoEntity;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.repositorios.ContratoCdpRepositorio;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.repositorios.ContratoRepositorio;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.repositorios.ContratoRpRepositorio;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.repositorios.ModificacionRepositorio;
import co.edu.unicauca.contratacionvri.contrato.fachadaServicios.DTORespuesta.ResumenContratoDTORespuesta;
import co.edu.unicauca.contratacionvri.excepciones.excepcionesPropias.EntidadNoExisteException;
import co.edu.unicauca.contratacionvri.excepciones.excepcionesPropias.ReglaNegocioException;
import lombok.RequiredArgsConstructor;

/** Utilidades comunes de los servicios del detalle del contrato (CDP, RP, pagos...). */
@Component
@RequiredArgsConstructor
public class ContratoDetalleSoporte {

    static final DateTimeFormatter FECHA = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final BigDecimal MITAD = new BigDecimal("0.5");

    private final ContratoRepositorio contratoRepositorio;
    private final ResumenContratoServicio resumenServicio;
    private final ContratoCdpRepositorio cdpRepositorio;
    private final ContratoRpRepositorio rpRepositorio;
    private final ModificacionRepositorio modificacionRepositorio;
    private final ControlAccesoContratos acceso;
    private final IVerificadorSuspension suspensiones;

    /** Para leer: 404 si no existe, 403 si el usuario es abogado y el contrato no es suyo. */
    public ContratoEntity contrato(Long id) {
        return acceso.verificar(contratoRepositorio.findById(id)
                .orElseThrow(() -> new EntidadNoExisteException("No existe un contrato con id " + id)));
    }

    /** Para modificar su detalle: 404 si no existe, 400 si está anulado, 409 si está suspendido. */
    public ContratoEntity contratoEditable(Long id) {
        return noSuspendido(noAnulado(contrato(id)));
    }

    /**
     * Igual que {@link #contratoEditable} pero bloquea la fila del contrato hasta que termine la
     * transacción. Para los cambios que tocan el dinero o numeran (pagos).
     */
    public ContratoEntity contratoBloqueado(Long id) {
        return noSuspendido(contratoBloqueadoAunSuspendido(id));
    }

    /**
     * Bloquea la fila del contrato y admite uno suspendido: para el otrosí (modificaciones), que
     * formaliza los ajustes de la suspensión, y para gestionar las propias suspensiones.
     */
    public ContratoEntity contratoBloqueadoAunSuspendido(Long id) {
        return noAnulado(acceso.verificar(contratoRepositorio.bloquear(id)
                .orElseThrow(() -> new EntidadNoExisteException("No existe un contrato con id " + id))));
    }

    /**
     * El saldo no puede quedar negativo: valor final ≥ pagos acumulados + anticipo. Se llama después
     * del cambio (el resumen consulta la base, y JPA envía antes los cambios pendientes).
     */
    public void validarSaldo(ContratoEntity contrato) {
        ResumenContratoDTORespuesta r = resumenServicio.resumen(contrato);
        if (r.getSaldo() != null && r.getSaldo().signum() < 0) {
            throw new ReglaNegocioException("El saldo del contrato " + contrato.getNumero() + " quedaría negativo ("
                    + r.getSaldo().toPlainString() + "): el valor final es " + r.getValorFinal().toPlainString()
                    + ", los pagos suman " + r.getPagosAcumulados().toPlainString() + " y el anticipo es "
                    + r.getValorAnticipo().toPlainString());
        }
    }

    /**
     * Tope del anticipo y de la suma de las adiciones en valor: no superan el 50 % del valor inicial del
     * contrato (valor sin IVA + IVA). Sin valor o sin valor inicial no hay nada que comparar. El sujeto
     * abre el mensaje ("El valor del anticipo", "La suma de las adiciones en valor").
     */
    public static void noSuperaLaMitad(BigDecimal valor, BigDecimal valorInicial, String sujeto) {
        if (valor == null || valorInicial == null) {
            return;
        }
        BigDecimal tope = valorInicial.multiply(MITAD);
        if (valor.compareTo(tope) > 0) {
            throw new ReglaNegocioException(sujeto + " (" + dinero(valor) + ") no puede superar el 50 % "
                    + "del valor inicial del contrato (" + dinero(tope) + " de " + dinero(valorInicial) + ")");
        }
    }

    /**
     * La suma de las adiciones en valor del contrato, con el valor que tendría la adición que se crea
     * (adicionId null) o se edita, no supera el 50 % del valor inicial.
     */
    public void validarSumaAdiciones(ContratoEntity contrato, Long adicionId, BigDecimal valor) {
        BigDecimal otras = modificacionRepositorio.sumarValor(contrato.getId(), adicionId);
        if (valor == null && otras == null) {
            return;
        }
        BigDecimal suma = (otras == null ? BigDecimal.ZERO : otras).add(valor == null ? BigDecimal.ZERO : valor);
        noSuperaLaMitad(suma, contrato.getValorInicial(), "La suma de las adiciones en valor");
    }

    /**
     * Al cambiar el valor sin IVA o el IVA, la suma de las adiciones en valor ya registradas no puede
     * quedar por encima del 50 % del nuevo valor inicial (el anticipo se valida al asignar el presupuesto).
     */
    public void validarAdicionesContraValorInicial(ContratoEntity contrato) {
        BigDecimal inicial = contrato.getValorInicial();
        if (inicial == null || contrato.getId() == null) {
            return;
        }
        BigDecimal suma = modificacionRepositorio.sumarValor(contrato.getId(), null);
        if (suma != null && suma.compareTo(inicial.multiply(MITAD)) > 0) {
            throw new ReglaNegocioException("El valor inicial del contrato (" + dinero(inicial) + ") no puede quedar por "
                    + "debajo del doble de la suma de sus adiciones en valor (" + dinero(suma) + "): las adiciones "
                    + "en valor no pueden superar el 50 % del valor inicial");
        }
    }

    /**
     * Último día de la ejecución: la fecha de terminación si ya se registró; si no, la terminación
     * estimada del resumen (inicio + plazo total − 1). Null si aún no hay inicio o plazo.
     */
    public LocalDate finEjecucion(ContratoEntity contrato) {
        if (contrato.getFechaTerminacion() != null) {
            return contrato.getFechaTerminacion();
        }
        return resumenServicio.resumen(contrato).getFechaTerminacionEstimada();
    }

    public ResumenContratoDTORespuesta resumen(ContratoEntity contrato) {
        return resumenServicio.resumen(contrato);
    }

    /** Aviso (no bloquea) si los CDP con valor no alcanzan a cubrir el valor final. */
    public List<String> advertenciaCdp(ContratoEntity contrato, ResumenContratoDTORespuesta resumen) {
        BigDecimal suma = cdpRepositorio.sumarValor(contrato.getId());
        BigDecimal valorFinal = resumen.getValorFinal();
        if (suma == null || valorFinal == null || suma.compareTo(valorFinal) >= 0) {
            return List.of();
        }
        return List.of("La suma de los CDP (" + dinero(suma) + ") es menor que el valor final del contrato ("
                + dinero(valorFinal) + ")");
    }

    /**
     * Avisos (no bloquean) de los RP: los de {@link #advertenciaRpValorFinal} y
     * {@link #advertenciaRpSuperaCdp}. Solo cuentan los RP y CDP con valor (los migrados del Excel solo
     * traen el número); sin ningún RP con valor no hay avisos.
     */
    public List<String> advertenciaRp(ContratoEntity contrato, ResumenContratoDTORespuesta resumen) {
        List<String> avisos = new ArrayList<>(advertenciaRpValorFinal(contrato, resumen));
        avisos.addAll(advertenciaRpSuperaCdp(contrato));
        return avisos;
    }

    /**
     * Aviso (no bloquea) si la suma de los RP con valor es distinta del valor final del contrato (valor
     * inicial + adiciones en valor): menor o mayor. Sin RP con valor o sin valor final no hay aviso.
     */
    public List<String> advertenciaRpValorFinal(ContratoEntity contrato, ResumenContratoDTORespuesta resumen) {
        BigDecimal suma = rpRepositorio.sumarValor(contrato.getId());
        BigDecimal valorFinal = resumen.getValorFinal();
        if (suma == null || valorFinal == null) {
            return List.of();
        }
        int comparacion = suma.compareTo(valorFinal);
        if (comparacion < 0) {
            return List.of("La suma de los RP (" + dinero(suma) + ") es menor que el valor final del contrato ("
                    + dinero(valorFinal) + ")");
        }
        if (comparacion > 0) {
            return List.of("La suma de los RP (" + dinero(suma) + ") supera el valor final del contrato ("
                    + dinero(valorFinal) + ")");
        }
        return List.of();
    }

    /**
     * Aviso (no bloquea) si la suma de los RP con valor supera la de los CDP con valor. Sin RP o sin
     * CDP con valor no hay aviso. También se revisa al guardar un CDP: uno editado puede quedar debajo.
     */
    public List<String> advertenciaRpSuperaCdp(ContratoEntity contrato) {
        BigDecimal rp = rpRepositorio.sumarValor(contrato.getId());
        BigDecimal cdp = cdpRepositorio.sumarValor(contrato.getId());
        if (rp == null || cdp == null || rp.compareTo(cdp) <= 0) {
            return List.of();
        }
        return List.of("La suma de los RP (" + dinero(rp) + ") supera la suma de los CDP (" + dinero(cdp) + ")");
    }

    /**
     * Aviso (no bloquea) si las adiciones en valor superan el 50 % del valor inicial. Ya no se pueden
     * registrar así ({@link #validarSumaAdiciones}); el aviso queda para los contratos guardados antes.
     */
    public List<String> advertenciaAdiciones(ResumenContratoDTORespuesta resumen) {
        BigDecimal inicial = resumen.getValorInicial();
        BigDecimal adiciones = resumen.getAdicionesValor();
        if (inicial == null || adiciones == null || adiciones.compareTo(inicial.multiply(MITAD)) <= 0) {
            return List.of();
        }
        return List.of("Las adiciones en valor (" + dinero(adiciones) + ") superan el 50 % del valor inicial ("
                + dinero(inicial) + ")");
    }

    static void noAnteriorA(LocalDate fecha, String nombre, LocalDate limite, String nombreLimite) {
        if (fecha != null && limite != null && fecha.isBefore(limite)) {
            throw new ReglaNegocioException("La fecha " + nombre + " (" + fecha.format(FECHA)
                    + ") no puede ser anterior a la fecha de " + nombreLimite + " del contrato (" + limite.format(FECHA) + ")");
        }
    }

    static String texto(String valor) {
        return Textos.limpiar(valor);
    }

    static String dinero(BigDecimal valor) {
        return valor == null ? "0" : valor.stripTrailingZeros().toPlainString();
    }

    private ContratoEntity noSuspendido(ContratoEntity c) {
        suspensiones.verificarNoSuspendido(c);
        return c;
    }

    private static ContratoEntity noAnulado(ContratoEntity c) {
        if (c.estaAnulado()) {
            throw new ReglaNegocioException("El contrato " + c.getNumero() + " está anulado y no se puede modificar");
        }
        return c;
    }
}
