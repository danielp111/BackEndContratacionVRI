package co.edu.unicauca.contratacionvri.configuracion;

import static co.edu.unicauca.contratacionvri.usuario.accesoADatos.modelos.Rol.ABOGADO;
import static co.edu.unicauca.contratacionvri.usuario.accesoADatos.modelos.Rol.ADMIN;
import static co.edu.unicauca.contratacionvri.usuario.accesoADatos.modelos.Rol.VICERRECTOR;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

import co.edu.unicauca.contratacionvri.seguridad.ConvertidorTokenUsuario;
import co.edu.unicauca.contratacionvri.seguridad.ManejadorErroresSeguridad;

/**
 * Seguridad de la API: sin estado, con el token de Google en {@code Authorization: Bearer} en cada
 * petición (ver ConfiguracionTokens). Permisos por rol según la ruta; el filtro "un abogado solo ve sus
 * contratos" se aplica en el dominio de contratos (ControlAccesoContratos), porque depende del registro.
 *
 * <pre>
 * Todos los roles              GET /api/** (salvo usuarios), GET /api/auth/yo
 * ADMIN                        todo: usuarios, maestros, catálogos y contratos (pagos y cierre incluidos)
 * ABOGADO (y ADMIN)            escribir en /api/contratos/** salvo pagos, cierre, anular y observaciones
 * ABOGADO                      crear contratos (POST /api/contratos) y sus datos de contacto (PUT /api/abogados/yo)
 * ADMIN                        generar el reporte SIRECI (POST /api/reportes-sireci/{anio}/{mes})
 * ADMIN y VICERRECTOR          consultar y descargar el reporte SIRECI (un abogado no: trae todos los contratos)
 * VICERRECTOR                  solo lectura
 * </pre>
 */
@Configuration
@EnableWebSecurity
public class ConfiguracionSeguridad {

    private static final String PAGOS = "/api/contratos/*/pagos/**";

    @Bean
    public SecurityFilterChain cadenaSeguridad(HttpSecurity http, ConvertidorTokenUsuario convertidor,
                                               ManejadorErroresSeguridad manejador) throws Exception {
        http
                .csrf(csrf -> csrf.disable()) // sin cookies de sesión: el token va en un encabezado
                .cors(Customizer.withDefaults()) // usa la configuración de ConfiguracionCors
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(h -> h.disable())
                .formLogin(f -> f.disable())
                .logout(l -> l.disable())
                .exceptionHandling(e -> e.authenticationEntryPoint(manejador).accessDeniedHandler(manejador))
                .oauth2ResourceServer(o -> o
                        .authenticationEntryPoint(manejador)
                        .accessDeniedHandler(manejador)
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(convertidor)))
                .authorizeHttpRequests(a -> a
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/error").permitAll()
                        .requestMatchers("/api/auth/**").authenticated()
                        .requestMatchers("/api/usuarios/**").hasRole(ADMIN.name())
                        // Pagos y cierre (acta final, certificación de pago): administrador financiero.
                        .requestMatchers(HttpMethod.GET, PAGOS).authenticated()
                        .requestMatchers(PAGOS).hasRole(ADMIN.name())
                        .requestMatchers("/api/contratos/*/cierre").hasRole(ADMIN.name())
                        // Reporte SIRECI: lo genera el ADMIN; lo consultan el ADMIN y el Vicerrector (trae todos los contratos).
                        .requestMatchers(HttpMethod.GET, "/api/reportes-sireci/**").hasAnyRole(ADMIN.name(), VICERRECTOR.name())
                        .requestMatchers("/api/reportes-sireci/**").hasRole(ADMIN.name())
                        .requestMatchers(HttpMethod.GET, "/api/**").authenticated()
                        // El abogado crea el contrato (a su nombre) y obtiene el número; el ADMIN no.
                        .requestMatchers(HttpMethod.POST, "/api/contratos").hasRole(ABOGADO.name())
                        // Contratos migrados (firmados antes del sistema, con su número original): solo el ADMIN.
                        .requestMatchers(HttpMethod.POST, "/api/contratos/migrados").hasRole(ADMIN.name())
                        // Anular y las observaciones (agregar y resolver) son del ADMIN; el abogado las lee.
                        .requestMatchers("/api/contratos/*/anular").hasRole(ADMIN.name())
                        .requestMatchers(HttpMethod.POST, "/api/contratos/*/observaciones").hasRole(ADMIN.name())
                        .requestMatchers("/api/contratos/*/observaciones/*/resolver").hasRole(ADMIN.name())
                        .requestMatchers("/api/contratos/**").hasAnyRole(ADMIN.name(), ABOGADO.name())
                        // El abogado registra el contratista, la entidad o el proyecto que necesita su
                        // contrato. Solo crear: editarlos e inactivarlos sigue siendo del ADMIN.
                        .requestMatchers(HttpMethod.POST, "/api/terceros/naturales", "/api/terceros/juridicas",
                                "/api/proyectos").hasAnyRole(ADMIN.name(), ABOGADO.name())
                        // El abogado actualiza sus propios datos de contacto; al resto los edita el ADMIN (PUT /{id}).
                        .requestMatchers(HttpMethod.PUT, "/api/abogados/yo").hasRole(ABOGADO.name())
                        .requestMatchers("/api/**").hasRole(ADMIN.name())
                        .anyRequest().denyAll());
        return http.build();
    }
}
