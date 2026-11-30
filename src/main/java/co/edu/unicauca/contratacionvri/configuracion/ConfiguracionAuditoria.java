package co.edu.unicauca.contratacionvri.configuracion;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

import co.edu.unicauca.contratacionvri.seguridad.UsuarioActual;

/**
 * Llena creado_en/actualizado_en y creado_por/actualizado_por en las entidades auditables con el id
 * del usuario autenticado. Fuera de una petición (carga inicial, tareas internas) quedan nulos.
 */
@Configuration
@EnableJpaAuditing(auditorAwareRef = "usuarioAuditor")
public class ConfiguracionAuditoria {

    @Bean
    public AuditorAware<Long> usuarioAuditor(UsuarioActual usuarioActual) {
        return usuarioActual::id;
    }
}
