package co.edu.unicauca.contratacionvri.contrato.fachadaServicios.servicios;

import java.time.Clock;
import java.time.LocalDate;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import co.edu.unicauca.contratacionvri.suspension.fachadaServicios.servicios.ISuspensionServicio;
import lombok.RequiredArgsConstructor;

/**
 * Pone al día el estado de los contratos cada día a las 00:05 (hora de Colombia) y al arrancar, por si
 * el servidor estuvo apagado a medianoche: primero las suspensiones (entrar o salir de SUSPENDIDO) y
 * luego las fechas que llegaron (una suscripción, un inicio, una terminación o un acta final
 * registrados a futuro cuentan desde su día). Se apaga con vri.contrato.tarea-estados.habilitada=false
 * (las pruebas llaman a los servicios con la fecha que necesitan).
 */
@Component
@ConditionalOnProperty(name = "vri.contrato.tarea-estados.habilitada", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
public class TareaEstadosContrato {

    private static final Logger log = LoggerFactory.getLogger(TareaEstadosContrato.class);

    private final ISuspensionServicio suspensiones;
    private final IContratoServicio contratos;
    private final Clock reloj;

    @Scheduled(cron = "0 5 0 * * *", zone = "America/Bogota")
    public void diaria() {
        actualizar();
    }

    @EventListener(ApplicationReadyEvent.class)
    public void alArrancar() {
        actualizar();
    }

    private void actualizar() {
        LocalDate hoy = LocalDate.now(reloj);
        try {
            int suspendidos = suspensiones.sincronizarEstados(hoy);
            int porFecha = contratos.actualizarEstadosPorFecha(hoy);
            if (suspendidos + porFecha > 0) {
                log.info("Estados de contratos al {}: {} por suspensiones y {} por fechas que llegaron", hoy, suspendidos, porFecha);
            }
        } catch (RuntimeException e) {
            log.error("No se pudo poner al día el estado de los contratos", e);
        }
    }
}
