package co.edu.unicauca.contratacionvri;

import java.time.Clock;
import java.time.LocalDate;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import co.edu.unicauca.contratacionvri.configuracion.ConfiguracionReloj;

/**
 * Reloj fijo de las pruebas: el 31 de diciembre del año en curso. Las pruebas usan fechas fijas del
 * año (fecha(6, 30)...) y el estado del contrato depende de que esas fechas ya hayan llegado; con el
 * reloj real, una terminación en junio sería futura si las pruebas corren en marzo.
 */
@TestConfiguration(proxyBeanMethods = false)
public class RelojPruebas {

    /** "Hoy" para el sistema durante las pruebas. */
    public static final LocalDate HOY = LocalDate.of(LocalDate.now(ConfiguracionReloj.ZONA).getYear(), 12, 31);

    @Bean
    @Primary
    public Clock relojPruebas() {
        return Clock.fixed(HOY.atStartOfDay(ConfiguracionReloj.ZONA).toInstant(), ConfiguracionReloj.ZONA);
    }
}
