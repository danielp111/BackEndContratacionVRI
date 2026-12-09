package co.edu.unicauca.contratacionvri.suspension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import co.edu.unicauca.contratacionvri.RelojPruebas;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

import co.edu.unicauca.contratacionvri.catalogo.accesoADatos.modelos.CatalogoItemEntity;
import co.edu.unicauca.contratacionvri.catalogo.accesoADatos.modelos.CodigoCatalogo;
import co.edu.unicauca.contratacionvri.contrato.ContratoPruebaBase;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.EstadoContrato;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.repositorios.ContratoRepositorio;
import co.edu.unicauca.contratacionvri.suspension.accesoADatos.repositorios.SuspensionContratoRepositorio;
import co.edu.unicauca.contratacionvri.suspension.fachadaServicios.servicios.ISuspensionServicio;

/**
 * Suspensiones del contrato: validación del periodo, paso a SUSPENDIDO y regreso al estado anterior,
 * bloqueo del contrato, su detalle y sus pagos durante la suspensión, y el otrosí permitido. Las
 * fechas van alrededor de hoy (el sistema usa el reloj fijo de RelojPruebas); el contrato empieza el 12 de enero.
 */
class SuspensionContratoTest extends ContratoPruebaBase {

    private static final LocalDate HOY = RelojPruebas.HOY;

    @Autowired
    private ISuspensionServicio servicio;

    @Autowired
    private ContratoRepositorio contratoRepositorio;

    @Autowired
    private SuspensionContratoRepositorio suspensionRepositorio;

    private CatalogoItemEntity enTiempo;

    @BeforeEach
    void catalogos() {
        enTiempo = item(CodigoCatalogo.TIPO_ADICION, "TIEMPO", "2", "ADICIÓN EN TIEMPO");
    }

    private Map<String, Object> enEjecucion() {
        Map<String, Object> p = completo();
        p.put("plazoDias", 365);
        p.put("fechaSuscripcion", fecha(1, 10));
        p.put("fechaInicio", fecha(1, 12));
        return p;
    }

    private static String dia(int desdeHoy) {
        return HOY.plusDays(desdeHoy).toString();
    }

    private static Map<String, Object> periodo(int desde, int hasta) {
        Map<String, Object> m = new HashMap<>();
        m.put("fechaInicio", dia(desde));
        m.put("fechaFin", dia(hasta));
        m.put("motivo", "Cierre temporal del laboratorio");
        return m;
    }

    private static String suspensiones(long contrato) {
        return URL + "/" + contrato + "/suspensiones";
    }

    private ResultActions suspender(long contrato, int desde, int hasta) throws Exception {
        return enviar("POST", suspensiones(contrato), periodo(desde, hasta));
    }

    private long idDe(ResultActions r) throws Exception {
        return json.readTree(r.andReturn().getResponse().getContentAsString()).get("id").asLong();
    }

    private EstadoContrato estado(long contrato) {
        return contratoRepositorio.findById(contrato).orElseThrow().getEstado();
    }

    // ------------------------------------------------------------------ periodo

    @Test
    void validaElPeriodoYLosCruces() throws Exception {
        long c = crearSuscritoId(enEjecucion());

        suspender(c, 10, 5).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje", containsString("no puede ser anterior a su fecha de inicio")));
        enviar("POST", suspensiones(c), Map.of("fechaInicio", fecha(1, 5), "fechaFin", fecha(1, 20)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje", containsString("antes del inicio del contrato")));
        enviar("POST", suspensiones(c), Map.of("motivo", "sin fechas"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigoError").value("GC-0005"))
                .andExpect(jsonPath("$.errores.fechaInicio").exists())
                .andExpect(jsonPath("$.errores.fechaFin").exists());

        long primera = idDe(suspender(c, 10, 20).andExpect(status().isCreated())
                .andExpect(jsonPath("$.dias").value(11))
                .andExpect(jsonPath("$.vigente").value(false))
                .andExpect(jsonPath("$.estadoAnterior").doesNotExist())
                .andExpect(jsonPath("$.registradaPor").exists()));
        suspender(c, 15, 25).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigoError").value("GC-0002"))
                .andExpect(jsonPath("$.mensaje", containsString("se cruza con otra")));
        long segunda = idDe(suspender(c, 21, 25).andExpect(status().isCreated()));

        // Al editar tampoco se cruzan, pero la suspensión no choca consigo misma.
        enviar("PUT", suspensiones(c) + "/" + segunda, periodo(18, 25)).andExpect(status().isConflict());
        enviar("PUT", suspensiones(c) + "/" + primera, periodo(8, 20)).andExpect(status().isOk())
                .andExpect(jsonPath("$.fechaInicio").value(dia(8)));

        mvc.perform(get(suspensiones(c))).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(segunda));
    }

    @Test
    void soloSeSuspendeUnContratoEnEjecucion() throws Exception {
        long enTramite = crearContratoId(minimo());
        suspender(enTramite, 1, 5).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje", containsString("Solo se puede suspender un contrato en ejecución")));

        Map<String, Object> suscrito = completo();
        suscrito.put("fechaSuscripcion", fecha(1, 10));
        long soloSuscrito = crearSuscritoId(suscrito);
        suspender(soloSuscrito, 1, 5).andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------------ estado y bloqueo

    @Test
    void unaSuspensionQueEmpiezaHoySuspendeYBloqueaSalvoElOtrosi() throws Exception {
        long c = crearSuscritoId(enEjecucion());
        String contrato = URL + "/" + c;

        long s = idDe(suspender(c, 0, 5).andExpect(status().isCreated())
                .andExpect(jsonPath("$.vigente").value(true))
                .andExpect(jsonPath("$.estadoAnterior").value("EN_EJECUCION")));
        mvc.perform(get(contrato)).andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("SUSPENDIDO"))
                .andExpect(jsonPath("$.suspensionVigente.id").value(s))
                .andExpect(jsonPath("$.suspensionVigente.fechaFin").value(dia(5)));

        // El contrato, su detalle, sus pagos, sus datos SIRECI y el cierre quedan bloqueados (409).
        enviar("PUT", contrato, enEjecucion()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigoError").value("GC-0013"))
                .andExpect(jsonPath("$.mensaje", containsString("está suspendido del " + dia(0) + " al " + dia(5))));
        enviar("POST", contrato + "/pagos", Map.of("valor", 1000, "fecha", dia(-1))).andExpect(status().isConflict());
        enviar("POST", contrato + "/cdp", Map.of("numero", "CDP-2")).andExpect(status().isConflict());
        enviar("POST", contrato + "/unspsc", Map.of("codigo", "80111600")).andExpect(status().isConflict());
        enviar("PUT", contrato + "/sireci", Map.of("observacionesSireci", "Suspendido", "vecesReportadoPrevias", 0))
                .andExpect(status().isConflict());
        enviar("PATCH", contrato + "/cierre", Map.of("fechaTerminacion", dia(1))).andExpect(status().isConflict());

        // El otrosí sí: amplía el plazo por la suspensión.
        Map<String, Object> otrosi = new HashMap<>();
        otrosi.put("tipoAdicionId", enTiempo.getId());
        otrosi.put("dias", 6);
        otrosi.put("fecha", dia(0));
        otrosi.put("documento", "Otrosí 1: amplía el plazo por la suspensión");
        enviar("POST", contrato + "/modificaciones", otrosi).andExpect(status().isCreated());

        // Terminarla antes: al borrarla el contrato vuelve a su estado y se puede editar.
        mvc.perform(delete(suspensiones(c) + "/" + s)).andExpect(status().isNoContent());
        assertThat(estado(c)).isEqualTo(EstadoContrato.EN_EJECUCION);
        mvc.perform(get(contrato)).andExpect(jsonPath("$.suspensionVigente").doesNotExist());
        enviar("PUT", contrato, enEjecucion()).andExpect(status().isOk());
    }

    @Test
    void acortarLaSuspensionVigenteDevuelveElEstado() throws Exception {
        long c = crearSuscritoId(enEjecucion());
        long s = idDe(suspender(c, -3, 10));
        assertThat(estado(c)).isEqualTo(EstadoContrato.SUSPENDIDO);

        enviar("PUT", suspensiones(c) + "/" + s, periodo(-3, -1)).andExpect(status().isOk())
                .andExpect(jsonPath("$.vigente").value(false))
                .andExpect(jsonPath("$.estadoAnterior").value("EN_EJECUCION"));
        assertThat(estado(c)).isEqualTo(EstadoContrato.EN_EJECUCION);
    }

    @Test
    void laTareaDiariaSuspendeYDevuelveElEstadoAnterior() throws Exception {
        long c = crearSuscritoId(enEjecucion());
        long s = idDe(suspender(c, 3, 5));
        assertThat(estado(c)).isEqualTo(EstadoContrato.EN_EJECUCION);

        // Antes del periodo el contrato se edita con normalidad.
        enviar("PUT", URL + "/" + c, enEjecucion()).andExpect(status().isOk());

        assertThat(servicio.sincronizarEstados(HOY.plusDays(3))).isEqualTo(1);
        assertThat(estado(c)).isEqualTo(EstadoContrato.SUSPENDIDO);
        assertThat(suspensionRepositorio.findById(s).orElseThrow().getEstadoAnterior()).isEqualTo(EstadoContrato.EN_EJECUCION);
        assertThat(servicio.sincronizarEstados(HOY.plusDays(5))).isZero();

        assertThat(servicio.sincronizarEstados(HOY.plusDays(6))).isEqualTo(1);
        assertThat(estado(c)).isEqualTo(EstadoContrato.EN_EJECUCION);
    }

    @Test
    void dosSuspensionesSeguidasConservanElEstadoAnterior() throws Exception {
        long c = crearSuscritoId(enEjecucion());
        suspender(c, 3, 5);
        long segunda = idDe(suspender(c, 6, 8));

        servicio.sincronizarEstados(HOY.plusDays(4));
        servicio.sincronizarEstados(HOY.plusDays(6));
        assertThat(estado(c)).isEqualTo(EstadoContrato.SUSPENDIDO);
        assertThat(suspensionRepositorio.findById(segunda).orElseThrow().getEstadoAnterior()).isEqualTo(EstadoContrato.EN_EJECUCION);
        servicio.sincronizarEstados(HOY.plusDays(9));
        assertThat(estado(c)).isEqualTo(EstadoContrato.EN_EJECUCION);
    }

    // ------------------------------------------------------------------ pagos y terminación

    @Test
    void lasSuspensionesYLosPagosNoSeCruzan() throws Exception {
        long c = crearSuscritoId(enEjecucion());
        pagar(c, 1000, dia(-20));

        suspender(c, -25, -15).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje", containsString("tiene pagos registrados en el periodo")));

        // Una suspensión ya terminada se registra; después de ella el contrato se edita con normalidad.
        suspender(c, -10, -5).andExpect(status().isCreated()).andExpect(jsonPath("$.vigente").value(false));
        assertThat(estado(c)).isEqualTo(EstadoContrato.EN_EJECUCION);
        enviar("PUT", URL + "/" + c, enEjecucion()).andExpect(status().isOk());

        enviar("POST", URL + "/" + c + "/pagos", Map.of("valor", 1000, "fecha", dia(-7)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje", containsString("cae dentro de la suspensión")));
        pagar(c, 1000, dia(-3));
    }

    @Test
    void laTerminacionNoCaeDentroNiAntesDeUnaSuspension() throws Exception {
        long c = crearSuscritoId(enEjecucion());
        long s = idDe(suspender(c, 5, 10));

        Map<String, Object> terminado = enEjecucion();
        terminado.put("fechaTerminacion", dia(0));
        enviar("PUT", URL + "/" + c, terminado).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje", containsString("Acorte o borre la suspensión primero")));
        enviar("PATCH", URL + "/" + c + "/cierre", Map.of("fechaTerminacion", dia(7))).andExpect(status().isBadRequest());

        mvc.perform(delete(suspensiones(c) + "/" + s)).andExpect(status().isNoContent());
        enviar("PUT", URL + "/" + c, terminado).andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("TERMINADO"));
        // Un contrato terminado ya no se suspende.
        suspender(c, 5, 10).andExpect(status().isBadRequest());
    }
}
