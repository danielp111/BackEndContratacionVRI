package co.edu.unicauca.contratacionvri.suspension.fachadaServicios.servicios;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

/**
 * Pone al día el estado SUSPENDIDO de los contratos cada día a las 00:05 (hora de Colombia) y al
 * arrancar, por si el servidor estuvo apagado a medianoche. Los servicios no dependen de ella: el
 * bloqueo mira las fechas de las suspensiones. Se apaga con vri.suspension.tarea.habilitada=false
 * (las pruebas llaman sincronizarEstados con la fecha que necesitan).
 */
@Component
@ConditionalOnProperty(name = "vri.suspension.tarea.habilitada", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
public class TareaSuspensiones {

    private static final Logger log = LoggerFactory.getLogger(TareaSuspensiones.class);

    private final ISuspensionServicio servicio;

    @Scheduled(cron = "0 5 0 * * *", zone = "America/Bogota")
    public void diaria() {
        sincronizar();
    }

    @EventListener(ApplicationReadyEvent.class)
    public void alArrancar() {
        sincronizar();
    }

    private void sincronizar() {
        try {
            int cambiados = servicio.sincronizarEstados(VerificadorSuspension.hoy());
            if (cambiados > 0) {
                log.info("Suspensiones: {} contrato(s) cambiaron de estado", cambiados);
            }
        } catch (RuntimeException e) {
            log.error("No se pudo poner al día el estado de los contratos suspendidos", e);
        }
    }
}
