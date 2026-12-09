package co.edu.unicauca.contratacionvri.configuracion;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Reloj del negocio, en hora de Colombia. Lo usan las reglas que dependen de "hoy": el estado del
 * contrato (una fecha cuenta cuando llega), las suspensiones, el avance programado y la vigencia de
 * creación. Las pruebas lo reemplazan por uno fijo (bean @Primary) para no depender del calendario.
 */
@Configuration
public class ConfiguracionReloj {

    public static final ZoneId ZONA = ZoneId.of("America/Bogota");

    @Bean
    public Clock reloj() {
        return Clock.system(ZONA);
    }
}
