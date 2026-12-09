package co.edu.unicauca.contratacionvri.estadisticas;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

import co.edu.unicauca.contratacionvri.catalogo.accesoADatos.modelos.CodigoCatalogo;
import co.edu.unicauca.contratacionvri.contrato.ContratoPruebaBase;
import co.edu.unicauca.contratacionvri.proyecto.accesoADatos.modelos.ProyectoEntity;
import co.edu.unicauca.contratacionvri.usuario.accesoADatos.modelos.Rol;

/**
 * Estadísticas de contratos: conteos por fuente, estado, proyecto y fechas de terminación, para los
 * tres roles. No cuentan los anulados; fuente y proyecto se pueden filtrar por vigencia.
 */
class EstadisticaRestControllerTest extends ContratoPruebaBase {

    private static final String URL_EST = "/api/estadisticas/contratos";
    private static final String ANIO_ACTUAL = String.valueOf(ANIO);

    @Autowired
    private JdbcTemplate jdbc;

    private ProyectoEntity sinContratos;

    /**
     * Cinco contratos de Laura; las fechas y el estado se fijan con SQL porque aquí solo importan
     * los conteos:
     * <ul>
     * <li>001 suscrito: Inversión, proyecto 5019, suscrito el 10/02, terminación pactada 30/06;</li>
     * <li>002 terminado: Inversión, proyecto 5019, suscrito el 05/03, pactada 31/07, terminado el 15/07;</li>
     * <li>003 en ejecución: sin fuente ni proyecto, suscrito el 01/05;</li>
     * <li>004 anulado: Inversión, proyecto 5019 y pactada 15/06 (datos que alcanzó a tener), que no
     * deben contar;</li>
     * <li>001 del año anterior: Inversión, proyecto 5019, sin fechas.</li>
     * </ul>
     */
    @BeforeEach
    void contratos() throws Exception {
        item(CodigoCatalogo.FUENTE_FINANCIACION, "FUNCIONAMIENTO", null, "Funcionamiento");
        sinContratos = new ProyectoEntity(6000);
        sinContratos.setNombre("Proyecto sin contratos");
        sinContratos.setDirector(ana);
        sinContratos = proyectoRepositorio.save(sinContratos);

        fijar(crearContratoId(completo()), "SUSCRITO", fecha(2, 10), fecha(6, 30), null);
        fijar(crearContratoId(completo()), "TERMINADO", fecha(3, 5), fecha(7, 31), fecha(7, 15));
        fijar(crearContratoId(minimo()), "EN_EJECUCION", fecha(5, 1), null, null);
        fijar(crearContratoId(completo()), "ANULADO", null, fecha(6, 15), null);
        Map<String, Object> anterior = completo();
        anterior.put("anio", ANIO - 1);
        crearContratoId(anterior);
    }

    private void fijar(long id, String estado, String suscripcion, String pactada, String terminacion) {
        jdbc.update("UPDATE contrato SET estado = ?, fecha_suscripcion = ?, fecha_terminacion_pactada = ?,"
                + " fecha_terminacion = ? WHERE id = ?",
                estado, fechaSql(suscripcion), fechaSql(pactada), fechaSql(terminacion), id);
    }

    private static java.sql.Date fechaSql(String fecha) {
        return fecha == null ? null : java.sql.Date.valueOf(LocalDate.parse(fecha));
    }

    private ResultActions consultar(String ruta, String... parametros) throws Exception {
        var peticion = get(URL_EST + ruta);
        for (int i = 0; i < parametros.length; i += 2) {
            peticion.param(parametros[i], parametros[i + 1]);
        }
        return mvc.perform(peticion);
    }

    @Test
    void porFuenteDeFinanciacionSinLosAnuladosYPorVigencia() throws Exception {
        // Todos los años: los tres vivos de este año y el del año anterior.
        consultar("/por-fuente-financiacion").andExpect(status().isOk())
                .andExpect(jsonPath("$.anio").doesNotExist())
                .andExpect(jsonPath("$.totalContratos").value(4))
                .andExpect(jsonPath("$.sinFuente").value(1))
                .andExpect(jsonPath("$.fuentes[*].nombre", contains("Funcionamiento", "Inversión")))
                .andExpect(jsonPath("$.fuentes[*].cantidad", contains(0, 3)))
                .andExpect(jsonPath("$.fuentes[1].id").value(inversion.getId()));

        consultar("/por-fuente-financiacion", "anio", ANIO_ACTUAL).andExpect(status().isOk())
                .andExpect(jsonPath("$.anio").value(ANIO))
                .andExpect(jsonPath("$.totalContratos").value(3))
                .andExpect(jsonPath("$.sinFuente").value(1))
                .andExpect(jsonPath("$.fuentes[*].cantidad", contains(0, 2)));
    }

    @Test
    void porEstadoConSuscripcionEnElRangoSinAnulado() throws Exception {
        consultar("/por-estado", "suscripcionDesde", fecha(1, 1), "suscripcionHasta", fecha(3, 5))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suscripcionDesde").value(fecha(1, 1)))
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.estados", hasSize(6)))
                .andExpect(jsonPath("$.estados[*].estado", contains("EN_TRAMITE", "SUSCRITO", "EN_EJECUCION",
                        "SUSPENDIDO", "TERMINADO", "LIQUIDADO")))
                .andExpect(jsonPath("$.estados[*].cantidad", contains(0, 1, 0, 0, 1, 0)));

        consultar("/por-estado", "suscripcionDesde", fecha(1, 1), "suscripcionHasta", fecha(12, 31))
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.estados[*].cantidad", contains(0, 1, 1, 0, 1, 0)));
    }

    @Test
    void porProyectoYDeUnProyectoSinLosAnuladosYPorVigencia() throws Exception {
        consultar("/por-proyecto").andExpect(status().isOk())
                .andExpect(jsonPath("$.totalContratos").value(4))
                .andExpect(jsonPath("$.sinProyecto").value(1))
                .andExpect(jsonPath("$.proyectos", hasSize(1)))
                .andExpect(jsonPath("$.proyectos[0].id").value(5019))
                .andExpect(jsonPath("$.proyectos[0].nombre").value("Proyecto de prueba"))
                .andExpect(jsonPath("$.proyectos[0].cantidad").value(3));
        consultar("/por-proyecto", "anio", ANIO_ACTUAL).andExpect(status().isOk())
                .andExpect(jsonPath("$.anio").value(ANIO))
                .andExpect(jsonPath("$.totalContratos").value(3))
                .andExpect(jsonPath("$.proyectos[0].cantidad").value(2));

        consultar("/por-proyecto/5019").andExpect(status().isOk()).andExpect(jsonPath("$.cantidad").value(3));
        consultar("/por-proyecto/5019", "anio", String.valueOf(ANIO - 1)).andExpect(jsonPath("$.cantidad").value(1));
        consultar("/por-proyecto/6000").andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Proyecto sin contratos"))
                .andExpect(jsonPath("$.cantidad").value(0));
        consultar("/por-proyecto/999999").andExpect(status().isNotFound());
        consultar("/por-proyecto/0").andExpect(status().isBadRequest());
    }

    @Test
    void porTerminacionPactadaYTerminacionConLaListaDeContratos() throws Exception {
        // El anulado tiene pactada el 15/06, dentro del rango, y no aparece.
        consultar("/por-terminacion-pactada", "desde", fecha(6, 1), "hasta", fecha(6, 30))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.desde").value(fecha(6, 1)))
                .andExpect(jsonPath("$.hasta").value(fecha(6, 30)))
                .andExpect(jsonPath("$.cantidad").value(1))
                .andExpect(jsonPath("$.contratos", hasSize(1)))
                .andExpect(jsonPath("$.contratos[0].numero").value("6.1-17.13/001"))
                .andExpect(jsonPath("$.contratos[0].anio").value(ANIO))
                .andExpect(jsonPath("$.contratos[0].estado").value("SUSCRITO"))
                .andExpect(jsonPath("$.contratos[0].contratista").value("Ana María Gómez López"))
                .andExpect(jsonPath("$.contratos[0].objeto").value("Prestar servicios profesionales de apoyo al proyecto 5019"))
                .andExpect(jsonPath("$.contratos[0].fecha").value(fecha(6, 30)));
        // Ordenados por la fecha.
        consultar("/por-terminacion-pactada", "desde", fecha(6, 1), "hasta", fecha(12, 31))
                .andExpect(jsonPath("$.cantidad").value(2))
                .andExpect(jsonPath("$.contratos[*].numero", contains("6.1-17.13/001", "6.1-17.13/002")))
                .andExpect(jsonPath("$.contratos[*].estado", not(hasItem("ANULADO"))));

        consultar("/por-terminacion", "desde", fecha(7, 15), "hasta", fecha(7, 15))
                .andExpect(jsonPath("$.cantidad").value(1))
                .andExpect(jsonPath("$.contratos[0].numero").value("6.1-17.13/002"))
                .andExpect(jsonPath("$.contratos[0].fecha").value(fecha(7, 15)));
        consultar("/por-terminacion", "desde", fecha(1, 1), "hasta", fecha(7, 14))
                .andExpect(jsonPath("$.cantidad").value(0))
                .andExpect(jsonPath("$.contratos", hasSize(0)));
    }

    @Test
    void rangosYAniosInvalidos() throws Exception {
        consultar("/por-estado", "suscripcionDesde", fecha(3, 1), "suscripcionHasta", fecha(2, 1))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("En el filtro de fecha de suscripción, la fecha hasta ("
                        + fecha(2, 1) + ") no puede ser anterior a la fecha desde (" + fecha(3, 1) + ")"))
                .andExpect(jsonPath("$.errores.suscripcionHasta").exists());
        consultar("/por-terminacion-pactada", "desde", fecha(3, 1), "hasta", fecha(2, 1))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errores.hasta").exists());
        consultar("/por-terminacion", "desde", fecha(3, 1), "hasta", fecha(2, 1))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errores.hasta").exists());

        consultar("/por-estado", "suscripcionDesde", fecha(1, 1)).andExpect(status().isBadRequest());
        consultar("/por-terminacion", "desde", "01/03/2026", "hasta", fecha(2, 1)).andExpect(status().isBadRequest());

        consultar("/por-fuente-financiacion", "anio", "1999").andExpect(status().isBadRequest());
        consultar("/por-proyecto", "anio", "2101").andExpect(status().isBadRequest());
        consultar("/por-proyecto/5019", "anio", "dos mil").andExpect(status().isBadRequest());
    }

    @Test
    void lasVenLosTresRolesConTodosLosContratos() throws Exception {
        // Un abogado ve todos los contratos, también los de otro abogado (aquí todos son de Laura).
        comoUsuario(carlos.getUsuario());
        consultar("/por-fuente-financiacion").andExpect(status().isOk()).andExpect(jsonPath("$.totalContratos").value(4));
        consultar("/por-proyecto/5019").andExpect(jsonPath("$.cantidad").value(3));

        comoUsuario(usuario("vicerrector@unicauca.edu.co", Rol.VICERRECTOR));
        consultar("/por-proyecto").andExpect(status().isOk()).andExpect(jsonPath("$.totalContratos").value(4));
        consultar("/por-terminacion", "desde", fecha(1, 1), "hasta", fecha(12, 31))
                .andExpect(status().isOk()).andExpect(jsonPath("$.cantidad").value(1));

        mvc.perform(get(URL_EST + "/por-fuente-financiacion").with(anonimo())).andExpect(status().isUnauthorized());
    }
}
