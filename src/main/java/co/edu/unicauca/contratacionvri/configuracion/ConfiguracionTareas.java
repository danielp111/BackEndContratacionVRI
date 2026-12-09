package co.edu.unicauca.contratacionvri.configuracion;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Activa las tareas programadas (@Scheduled), por ahora solo TareaSuspensiones. */
@Configuration
@EnableScheduling
public class ConfiguracionTareas {
}
