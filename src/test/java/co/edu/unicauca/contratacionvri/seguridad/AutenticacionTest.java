package co.edu.unicauca.contratacionvri.seguridad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.function.Consumer;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;

import com.nimbusds.jwt.JWTClaimsSet;

import co.edu.unicauca.contratacionvri.PruebaIntegracionBase;
import co.edu.unicauca.contratacionvri.usuario.accesoADatos.modelos.Rol;
import co.edu.unicauca.contratacionvri.usuario.accesoADatos.modelos.UsuarioEntity;
import co.edu.unicauca.contratacionvri.usuario.fachadaServicios.DTOPeticion.UsuarioDTOPeticion;

/** Token, usuario registrado, permisos por rol y auditoría. */
class AutenticacionTest extends PruebaIntegracionBase {

    @Autowired
    private ServicioAutenticacion servicioAutenticacion;

    /** Claims de un token local válido para el correo, que cada prueba altera. */
    private JWTClaimsSet.Builder claims(String correo) {
        return new JWTClaimsSet.Builder()
                .issuer(ConfiguracionTokens.EMISOR_LOCAL)
                .audience(clientIdPruebas())
                .subject("local:" + correo)
                .claim("email", correo)
                .claim("email_verified", true)
                .claim("hd", "unicauca.edu.co")
                .issueTime(new Date())
                .expirationTime(Date.from(Instant.now().plusSeconds(600)));
    }

    private String tokenCon(Consumer<JWTClaimsSet.Builder> cambio) {
        JWTClaimsSet.Builder b = claims(CORREO_ADMIN_PRUEBAS);
        cambio.accept(b);
        return token(b.build());
    }

    private org.springframework.test.web.servlet.ResultActions conToken(String token) throws Exception {
        return mvc.perform(get("/api/dependencias").header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    @Nested
    class Token {

        @Test
        void sinTokenResponde401() throws Exception {
            mvc.perform(get("/api/dependencias").with(anonimo()))
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                    .andExpect(jsonPath("$.codigoError").value("GC-0011"))
                    .andExpect(jsonPath("$.codigoHttp").value(401));
        }

        @Test
        void tokenMalFormadoOFirmadoConOtraClaveResponde401() throws Exception {
            conToken("no-es-un-jwt").andExpect(status().isUnauthorized()).andExpect(jsonPath("$.codigoError").value("GC-0011"));
            String valido = token(CORREO_ADMIN_PRUEBAS);
            String alterado = valido.substring(0, valido.lastIndexOf('.') + 1) + "firmaFalsa";
            conToken(alterado).andExpect(status().isUnauthorized());
        }

        @Test
        void tokenVencidoResponde401() throws Exception {
            conToken(tokenCon(b -> b.issueTime(Date.from(Instant.now().minusSeconds(7200)))
                    .expirationTime(Date.from(Instant.now().minusSeconds(3600)))))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.mensaje").value("El token venció; inicie sesión de nuevo"));
        }

        @Test
        void rechazaOtroDominio() throws Exception {
            conToken(tokenCon(b -> b.claim("hd", "gmail.com")))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.mensaje").value("Solo se aceptan cuentas institucionales @unicauca.edu.co"));
            // Cuenta personal de Gmail: no trae hd.
            conToken(tokenCon(b -> b.claim("hd", null).claim("email", "alguien@gmail.com")))
                    .andExpect(status().isUnauthorized());
            // hd correcto pero correo de otro dominio.
            conToken(tokenCon(b -> b.claim("email", "admin.pruebas@unicauca.edu.co.evil.com")))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void rechazaCorreoNoVerificadoOtraAudienciaYOtroEmisor() throws Exception {
            conToken(tokenCon(b -> b.claim("email_verified", false)))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.mensaje").value(containsString("no está verificado")));
            conToken(tokenCon(b -> b.audience("otro-cliente.apps.googleusercontent.com")))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.mensaje").value("El token no fue emitido para este sistema"));
            // Un token HS256 que dice venir de Google: solo los locales se firman con la clave.
            conToken(tokenCon(b -> b.issuer("https://accounts.google.com")))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    class Usuario {

        @Test
        void correoNoRegistradoResponde403() throws Exception {
            conToken(token("nadie@unicauca.edu.co"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.codigoError").value("GC-0012"))
                    .andExpect(jsonPath("$.mensaje").value(containsString("no está registrado")));
        }

        @Test
        void usuarioInactivoResponde403() throws Exception {
            UsuarioEntity u = usuario("inactivo@unicauca.edu.co", Rol.ABOGADO);
            u.setActivo(false);
            usuarioRepositorio.save(u);
            conToken(token("inactivo@unicauca.edu.co"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.mensaje").value("El usuario inactivo@unicauca.edu.co está inactivo"));
        }

        @Test
        void yoDevuelveElUsuarioYSuRol() throws Exception {
            mvc.perform(get("/api/auth/yo"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(usuarioPruebas.getId()))
                    .andExpect(jsonPath("$.correo").value(CORREO_ADMIN_PRUEBAS))
                    .andExpect(jsonPath("$.rol").value("ADMIN"))
                    .andExpect(jsonPath("$.abogadoId").doesNotExist());
            mvc.perform(get("/api/auth/yo").with(anonimo())).andExpect(status().isUnauthorized());
        }

        @Test
        void conGoogleGuardaElGoogleIdEnElPrimerIngresoYLuegoBuscaPorEl() {
            UsuarioEntity u = usuario("nuevo@unicauca.edu.co", Rol.VICERRECTOR);

            assertThat(servicioAutenticacion.resolver("google-123", "Nuevo@Unicauca.edu.co").id()).isEqualTo(u.getId());
            assertThat(usuarioRepositorio.findById(u.getId()).orElseThrow().getGoogleId()).isEqualTo("google-123");
            // Ya vinculado: lo encuentra por google_id aunque el token traiga otro correo.
            assertThat(servicioAutenticacion.resolver("google-123", "otro@unicauca.edu.co").id()).isEqualTo(u.getId());
            // Otra cuenta de Google con el mismo correo: no reemplaza la vinculada.
            assertThatThrownBy(() -> servicioAutenticacion.resolver("google-999", "nuevo@unicauca.edu.co"))
                    .isInstanceOf(UsuarioNoAutorizadoException.class)
                    .hasMessageContaining("no coincide");
        }

        @Test
        void conTokenLocalNoTocaElGoogleId() throws Exception {
            mvc.perform(get("/api/auth/yo")).andExpect(status().isOk());
            assertThat(usuarioRepositorio.findById(usuarioPruebas.getId()).orElseThrow().getGoogleId()).isNull();
        }
    }

    @Nested
    class Roles {

        @Test
        void elVicerrectorSoloLee() throws Exception {
            comoUsuario(usuario("vice@unicauca.edu.co", Rol.VICERRECTOR));
            mvc.perform(get("/api/dependencias")).andExpect(status().isOk());
            mvc.perform(get("/api/contratos")).andExpect(status().isOk());
            mvc.perform(post("/api/dependencias").contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"X\"}"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.codigoError").value("GC-0012"));
            mvc.perform(post("/api/contratos").contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isForbidden());
            mvc.perform(get("/api/usuarios")).andExpect(status().isForbidden());
        }

        @Test
        void elAbogadoNoAdministraMaestrosNiUsuariosNiPagosNiCierre() throws Exception {
            comoUsuario(usuario("abogado@unicauca.edu.co", Rol.ABOGADO));
            mvc.perform(get("/api/dependencias")).andExpect(status().isOk());
            mvc.perform(post("/api/dependencias").contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"X\"}"))
                    .andExpect(status().isForbidden());
            mvc.perform(patch("/api/catalogos/ASEGURADORA/estado").param("activo", "false")).andExpect(status().isForbidden());
            mvc.perform(get("/api/usuarios")).andExpect(status().isForbidden());
            mvc.perform(post("/api/contratos/1/pagos").contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isForbidden());
            mvc.perform(put("/api/contratos/1/pagos/1").contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isForbidden());
            mvc.perform(patch("/api/contratos/1/cierre").contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isForbidden());
        }

        @Test
        void elAbogadoCreaTercerosYProyectosPeroNoLosEditaNiInactiva() throws Exception {
            long cc = item("TIPO_IDENTIFICACION", "CC", "3", "CÉDULA DE CIUDADANÍA").getId();
            long nit = item("TIPO_IDENTIFICACION", "NIT", "1", "NIT").getId();
            UsuarioEntity abogado = usuario("abogado@unicauca.edu.co", Rol.ABOGADO);
            comoUsuario(abogado);

            Map<String, Object> natural = Map.of("tipoIdentificacionId", cc, "numeroDocumento", "1061000111",
                    "nombres", "Rosa", "apellidos", "Contratista");
            long naturalId = crear("/api/terceros/naturales", natural);
            long juridicaId = crear("/api/terceros/juridicas",
                    Map.of("tipoIdentificacionId", nit, "numeroDocumento", "900123456", "razonSocial", "Empresa SAS"));
            long proyectoId = crear("/api/proyectos",
                    Map.of("idProyecto", 5019, "nombre", "Proyecto de prueba", "directorTerceroId", naturalId));
            assertThat(terceroRepositorio.findById(naturalId).orElseThrow().getCreadoPor()).isEqualTo(abogado.getId());

            // Editar e inactivar sigue siendo del ADMIN.
            mvc.perform(put("/api/terceros/naturales/" + naturalId).contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(natural))).andExpect(status().isForbidden());
            mvc.perform(patch("/api/terceros/" + juridicaId + "/estado").param("activo", "false"))
                    .andExpect(status().isForbidden());
            mvc.perform(put("/api/proyectos/" + proyectoId).contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isForbidden());
            mvc.perform(patch("/api/proyectos/" + proyectoId + "/estado").param("activo", "false"))
                    .andExpect(status().isForbidden());

            // El vicerrector no los crea.
            comoUsuario(usuario("vice@unicauca.edu.co", Rol.VICERRECTOR));
            for (String url : new String[] { "/api/terceros/naturales", "/api/terceros/juridicas", "/api/proyectos" }) {
                mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content("{}"))
                        .andExpect(status().isForbidden());
            }
        }

        @Test
        void elAdminNoPuedeQuitarseSuRolNiInactivarse() throws Exception {
            mvc.perform(put("/api/usuarios/" + usuarioPruebas.getId()).contentType(MediaType.APPLICATION_JSON)
                            .content(json.writeValueAsString(new UsuarioDTOPeticion(CORREO_ADMIN_PRUEBAS, "Admin", Rol.ABOGADO))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensaje").value(containsString("rol ADMIN")));
            mvc.perform(patch("/api/usuarios/" + usuarioPruebas.getId() + "/estado").param("activo", "false"))
                    .andExpect(status().isBadRequest());
            // A otro administrador sí.
            UsuarioEntity otro = usuario("otro.admin@unicauca.edu.co", Rol.ADMIN);
            mvc.perform(patch("/api/usuarios/" + otro.getId() + "/estado").param("activo", "false"))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void llenaCreadoPorYActualizadoPorConElUsuario() throws Exception {
        long id = crear("/api/dependencias", Map.of("nombre", "Oficina de pruebas"));
        var d = dependenciaRepositorio.findById(id).orElseThrow();
        assertThat(d.getCreadoPor()).isEqualTo(usuarioPruebas.getId());
        assertThat(d.getActualizadoPor()).isEqualTo(usuarioPruebas.getId());
    }

    @Test
    void elAdminInicialSeCreaSoloSiNoExiste() {
        AdminInicial inicial = new AdminInicial(usuarioRepositorio);
        ReflectionTestUtils.setField(inicial, "correo", " Primero@Unicauca.edu.co ");
        inicial.run(null);
        UsuarioEntity admin = usuarioRepositorio.findByCorreo("primero@unicauca.edu.co").orElseThrow();
        assertThat(admin.getRol()).isEqualTo(Rol.ADMIN);
        assertThat(admin.getActivo()).isTrue();

        // Ya existe (aunque se haya cambiado su rol): no lo toca ni lo duplica.
        admin.setRol(Rol.VICERRECTOR);
        usuarioRepositorio.save(admin);
        inicial.run(null);
        assertThat(usuarioRepositorio.findByCorreo("primero@unicauca.edu.co").orElseThrow().getRol()).isEqualTo(Rol.VICERRECTOR);

        ReflectionTestUtils.setField(inicial, "correo", "alguien@gmail.com");
        assertThatThrownBy(() -> inicial.run(null)).isInstanceOf(IllegalStateException.class);
    }
}
