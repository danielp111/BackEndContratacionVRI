package co.edu.unicauca.contratacionvri.contrato;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import co.edu.unicauca.contratacionvri.RelojPruebas;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.EstadoContrato;
import co.edu.unicauca.contratacionvri.contrato.fachadaServicios.servicios.IContratoServicio;

/**
 * Cada estado empieza el día de su fecha: un inicio o una terminación registrados a futuro se
 * aceptan, pero el contrato no cambia de estado hasta que la fecha llega (lo hace la tarea diaria,
 * {@link IContratoServicio#actualizarEstadosPorFecha}). Hoy es el 31 de diciembre ({@link RelojPruebas}).
 */
class ContratoEstadoPorFechaTest extends ContratoPruebaBase {

    private static final LocalDate HOY = RelojPruebas.HOY;

    @Autowired
    private IContratoServicio servicio;

    @Autowired
    private JdbcTemplate jdbc;

    private static String dia(int desdeHoy) {
        return HOY.plusDays(desdeHoy).toString();
    }

    private Map<String, Object> enEjecucion() {
        Map<String, Object> p = completo();
        p.put("plazoDias", 365);
        p.put("fechaSuscripcion", fecha(1, 10));
        p.put("fechaInicio", fecha(1, 12));
        return p;
    }

    private EstadoContrato estado(long contrato) {
        return contratoRepositorio.findById(contrato).orElseThrow().getEstado();
    }

    private Map<String, Object> suspension(int desde, int hasta) {
        Map<String, Object> m = new HashMap<>();
        m.put("fechaInicio", dia(desde));
        m.put("fechaFin", dia(hasta));
        return m;
    }

    @Test
    void unaTerminacionFuturaDejaElContratoEnEjecucionHastaSuDia() throws Exception {
        long c = crearSuscritoId(enEjecucion());
        Map<String, Object> conTerminacion = enEjecucion();
        conTerminacion.put("fechaTerminacion", dia(10));

        enviar("PUT", URL + "/" + c, conTerminacion).andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_EJECUCION"))
                .andExpect(jsonPath("$.fechaTerminacion").value(dia(10)));
        // El avance programado sigue contando los días: no salta a 100 antes de la terminación.
        mvc.perform(get(URL + "/" + c + "/resumen")).andExpect(status().isOk())
                .andExpect(jsonPath("$.avanceFisicoProgramado").value(96.99));

        assertThat(servicio.actualizarEstadosPorFecha(HOY.plusDays(9))).isZero();
        assertThat(estado(c)).isEqualTo(EstadoContrato.EN_EJECUCION);
        assertThat(servicio.actualizarEstadosPorFecha(HOY.plusDays(10))).isEqualTo(1);
        assertThat(estado(c)).isEqualTo(EstadoContrato.TERMINADO);
        assertThat(servicio.actualizarEstadosPorFecha(HOY.plusDays(11))).isZero();
    }

    @Test
    void unInicioFuturoDejaElContratoSuscritoHastaSuDia() throws Exception {
        Map<String, Object> p = completo();
        p.put("fechaSuscripcion", fecha(12, 20));
        p.put("fechaInicio", dia(3));
        long c = crearSuscritoId(p);
        assertThat(estado(c)).isEqualTo(EstadoContrato.SUSCRITO);

        // Mientras no empieza no se puede suspender.
        enviar("POST", URL + "/" + c + "/suspensiones", suspension(5, 8)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje", containsString("Solo se puede suspender un contrato en ejecución")));

        assertThat(servicio.actualizarEstadosPorFecha(HOY.plusDays(3))).isEqualTo(1);
        assertThat(estado(c)).isEqualTo(EstadoContrato.EN_EJECUCION);
    }

    @Test
    void elCierreConActaFinalFuturaNoLiquidaTodavia() throws Exception {
        Map<String, Object> sinPagos = enEjecucion();
        sinPagos.put("numeroPagos", 0);
        long c = crearSuscritoId(sinPagos);
        enviar("PATCH", URL + "/" + c + "/cierre", Map.of("fechaTerminacion", dia(0), "fechaActaFinal", dia(5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("TERMINADO"));

        assertThat(servicio.actualizarEstadosPorFecha(HOY.plusDays(5))).isEqualTo(1);
        assertThat(estado(c)).isEqualTo(EstadoContrato.LIQUIDADO);
    }

    /**
     * Contratos guardados con la regla anterior (el estado contaba toda fecha registrada, aun futura):
     * la tarea los devuelve al estado que corresponde a sus fechas de hoy.
     */
    @Test
    void laTareaDevuelveASuEstadoAUnContratoAdelantado() throws Exception {
        // Inicio ya llegado y terminación futura: vuelve a EN_EJECUCION (el caso más común).
        Map<String, Object> enCurso = enEjecucion();
        long iniciado = crearSuscritoId(enCurso);
        enCurso.put("fechaTerminacion", dia(10));
        enviar("PUT", URL + "/" + iniciado, enCurso).andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_EJECUCION"));

        // Inicio y terminación futuros: vuelve a SUSCRITO.
        Map<String, Object> porIniciar = completo();
        porIniciar.put("fechaSuscripcion", fecha(12, 20));
        porIniciar.put("fechaInicio", dia(3));
        long sinIniciar = crearSuscritoId(porIniciar);
        porIniciar.put("fechaTerminacion", dia(10));
        enviar("PUT", URL + "/" + sinIniciar, porIniciar).andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("SUSCRITO"));

        // Así quedaron guardados con la regla anterior.
        jdbc.update("UPDATE contrato SET estado = 'TERMINADO' WHERE id IN (?, ?)", iniciado, sinIniciar);

        assertThat(servicio.actualizarEstadosPorFecha(HOY)).isEqualTo(2);
        assertThat(estado(iniciado)).isEqualTo(EstadoContrato.EN_EJECUCION);
        assertThat(estado(sinIniciar)).isEqualTo(EstadoContrato.SUSCRITO);
        // Ya están bien: se revisan, pero no cambian.
        assertThat(servicio.actualizarEstadosPorFecha(HOY)).isZero();
    }

    @Test
    void conTerminacionFuturaLaSuspensionDebeTerminarAntes() throws Exception {
        long c = crearSuscritoId(enEjecucion());
        Map<String, Object> conTerminacion = enEjecucion();
        conTerminacion.put("fechaTerminacion", dia(20));
        enviar("PUT", URL + "/" + c, conTerminacion).andExpect(status().isOk());

        enviar("POST", URL + "/" + c + "/suspensiones", suspension(15, 20)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje", containsString("debe terminar antes de la fecha de terminación")));
        enviar("POST", URL + "/" + c + "/suspensiones", suspension(2, 10)).andExpect(status().isCreated());
    }
}
