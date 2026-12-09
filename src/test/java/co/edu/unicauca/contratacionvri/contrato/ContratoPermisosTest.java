package co.edu.unicauca.contratacionvri.contrato;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import co.edu.unicauca.contratacionvri.usuario.accesoADatos.modelos.Rol;

/** Un abogado solo lista, lee y modifica sus contratos; el ADMIN, todos; el vicerrector solo lee. */
class ContratoPermisosTest extends ContratoPruebaBase {

    private long deLaura;
    private long deCarlos;

    @BeforeEach
    void contratos() throws Exception {
        // Los crea cada abogado (enviar() usa el token del responsable).
        deLaura = crearContratoId(minimo());
        Map<String, Object> m = minimo();
        m.put("responsableId", carlos.getId());
        deCarlos = crearContratoId(m);
        comoUsuario(laura.getUsuario());
    }

    @Test
    void elAbogadoSoloListaSusContratos() throws Exception {
        mvc.perform(get(URL)).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.contenido[0].id").value(deLaura));
        mvc.perform(get(URL).param("responsableId", carlos.getId().toString()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigoError").value("GC-0012"));
        mvc.perform(get("/api/abogados/" + laura.getId() + "/contratos")).andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido", hasSize(1)));
        mvc.perform(get("/api/abogados/" + carlos.getId() + "/contratos")).andExpect(status().isForbidden());
    }

    @Test
    void elAbogadoNoLeeNiModificaContratosAjenos() throws Exception {
        mvc.perform(get(URL + "/" + deLaura)).andExpect(status().isOk());
        mvc.perform(get(URL + "/" + deCarlos))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensaje").value(containsString("no está a su cargo")));
        mvc.perform(get(URL + "/" + deCarlos + "/resumen")).andExpect(status().isForbidden());

        Map<String, Object> cambio = minimo();
        cambio.put("responsableId", carlos.getId());
        enviar("PUT", URL + "/" + deCarlos, cambio).andExpect(status().isForbidden());
        enviar("PATCH", URL + "/" + deCarlos + "/anular", Map.of("motivo", "No se usó")).andExpect(status().isForbidden());

        // Detalle y observaciones.
        mvc.perform(get(URL + "/" + deCarlos + "/cdp")).andExpect(status().isForbidden());
        enviar("POST", URL + "/" + deCarlos + "/cdp", Map.of("numero", "CDP-1")).andExpect(status().isForbidden());
        enviar("POST", URL + "/" + deCarlos + "/unspsc", Map.of("codigo", "80111600")).andExpect(status().isForbidden());
        mvc.perform(get(URL + "/" + deCarlos + "/observaciones")).andExpect(status().isForbidden());
        enviar("POST", URL + "/" + deCarlos + "/observaciones", Map.of("campo", "OBJETO", "texto", "Revisar"))
                .andExpect(status().isForbidden());

        // Los suyos sí.
        enviar("POST", URL + "/" + deLaura + "/cdp", Map.of("numero", "CDP-1")).andExpect(status().isCreated());
    }

    @Test
    void lasObservacionesYLaAnulacionSonDelAdminYElAbogadoLasLee() throws Exception {
        comoUsuario(usuarioPruebas);
        String texto = enviar("POST", URL + "/" + deLaura + "/observaciones", Map.of("campo", "OBJETO", "texto", "Revisar"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.autorId").value(usuarioPruebas.getId()))
                .andReturn().getResponse().getContentAsString();
        long observacion = json.readTree(texto).get("id").asLong();

        comoUsuario(laura.getUsuario());
        mvc.perform(get(URL + "/" + deLaura + "/observaciones")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get(URL + "/" + deLaura + "/observaciones/conteo")).andExpect(status().isOk())
                .andExpect(jsonPath("$.pendientes").value(1));
        enviar("POST", URL + "/" + deLaura + "/observaciones", Map.of("campo", "OBJETO", "texto", "Revisar"))
                .andExpect(status().isForbidden());
        enviar("PATCH", URL + "/" + deLaura + "/observaciones/" + observacion + "/resolver", Map.of("respuesta", "Listo"))
                .andExpect(status().isForbidden());
        enviar("PATCH", URL + "/" + deLaura + "/anular", Map.of("motivo", "No se usó")).andExpect(status().isForbidden());

        comoUsuario(usuarioPruebas);
        enviar("PATCH", URL + "/" + deLaura + "/observaciones/" + observacion + "/resolver", Map.of("respuesta", "Listo"))
                .andExpect(status().isOk());
        enviar("PATCH", URL + "/" + deLaura + "/anular", Map.of("motivo", "No se usó")).andExpect(status().isOk());
    }

    @Test
    void elAdminNoCreaContratos() throws Exception {
        comoUsuario(usuarioPruebas);
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(minimo())))
                .andExpect(status().isForbidden());
    }

    @Test
    void elAbogadoSoloCreaYMantieneContratosASuNombre() throws Exception {
        crearContratoId(minimo()); // responsable Laura
        Map<String, Object> ajeno = minimo();
        ajeno.put("responsableId", carlos.getId());
        enviar("POST", URL, ajeno).andExpect(status().isForbidden());

        // No puede pasarle su contrato a otro abogado (eso lo hace el ADMIN).
        enviar("PUT", URL + "/" + deLaura, ajeno).andExpect(status().isForbidden());
        comoUsuario(usuarioPruebas);
        enviar("PUT", URL + "/" + deLaura, ajeno).andExpect(status().isOk())
                .andExpect(jsonPath("$.responsableId").value(carlos.getId()));
    }

    @Test
    void laTerminacionYLaTerminacionPactadaSoloLasRegistraElAdmin() throws Exception {
        comoUsuario(usuarioPruebas);
        Map<String, Object> enEjecucion = completo();
        enEjecucion.put("fechaSuscripcion", fecha(1, 10));
        enEjecucion.put("fechaInicio", fecha(1, 15));
        long id = crearSuscritoId(enEjecucion);

        comoUsuario(laura.getUsuario());
        Map<String, Object> conTerminacion = new java.util.LinkedHashMap<>(enEjecucion);
        conTerminacion.put("fechaTerminacion", fecha(12, 31));
        enviar("PUT", URL + "/" + id, conTerminacion)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensaje").value(containsString("solo las registra el administrador")));
        Map<String, Object> conPactada = new java.util.LinkedHashMap<>(enEjecucion);
        conPactada.put("fechaTerminacionPactada", fecha(5, 15));
        enviar("PUT", URL + "/" + id, conPactada).andExpect(status().isForbidden());

        // El ADMIN sí; luego el abogado guarda otros cambios reenviándolas sin cambiar.
        comoUsuario(usuarioPruebas);
        conTerminacion.put("fechaTerminacionPactada", fecha(5, 15));
        enviar("PUT", URL + "/" + id, conTerminacion).andExpect(status().isOk())
                .andExpect(jsonPath("$.fechaTerminacion").value(fecha(12, 31)))
                .andExpect(jsonPath("$.fechaTerminacionPactada").value(fecha(5, 15)));
        comoUsuario(laura.getUsuario());
        conTerminacion.put("objeto", "Objeto corregido por la abogada");
        enviar("PUT", URL + "/" + id, conTerminacion).andExpect(status().isOk());
        // Tampoco puede quitarlas.
        enviar("PUT", URL + "/" + id, enEjecucion).andExpect(status().isForbidden());
    }

    @Test
    void unUsuarioAbogadoSinDatosDeAbogadoNoVeContratos() throws Exception {
        comoUsuario(usuario("sin.datos@unicauca.edu.co", Rol.ABOGADO));
        mvc.perform(get(URL)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensaje").value(containsString("no tiene datos de abogado")));
    }

    @Test
    void elVicerrectorVeTodosYNoModifica() throws Exception {
        comoUsuario(usuario("vice@unicauca.edu.co", Rol.VICERRECTOR));
        mvc.perform(get(URL)).andExpect(jsonPath("$.totalElementos").value(2));
        mvc.perform(get(URL + "/" + deCarlos)).andExpect(status().isOk());
        enviar("PUT", URL + "/" + deCarlos, minimo()).andExpect(status().isForbidden());
        enviar("POST", URL + "/" + deCarlos + "/observaciones", Map.of("campo", "OBJETO", "texto", "x"))
                .andExpect(status().isForbidden());
    }

    @Test
    void elPagoGuardaQuienLoRegistro() throws Exception {
        comoUsuario(usuarioPruebas);
        Map<String, Object> m = completo();
        m.put("fechaSuscripcion", fecha(1, 10));
        m.put("fechaInicio", fecha(1, 11));
        long id = crearSuscritoId(m);
        enviar("POST", URL + "/" + id + "/pagos", Map.of("valor", 1000, "fecha", fecha(2, 1)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.registradoPorId").value(usuarioPruebas.getId()));
    }
}
