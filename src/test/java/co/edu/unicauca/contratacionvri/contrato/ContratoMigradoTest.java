package co.edu.unicauca.contratacionvri.contrato;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import co.edu.unicauca.contratacionvri.catalogo.accesoADatos.modelos.CodigoCatalogo;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.ContratoEntity;
import co.edu.unicauca.contratacionvri.reportesireci.fachadaServicios.servicios.CalculadoraFilaSireci;
import co.edu.unicauca.contratacionvri.tipocontrato.accesoADatos.modelos.ConsecutivoEntity;
import co.edu.unicauca.contratacionvri.tipocontrato.accesoADatos.modelos.ConsecutivoId;
import co.edu.unicauca.contratacionvri.usuario.accesoADatos.modelos.Rol;

/**
 * Contratos migrados (firmados antes del sistema) con su número original: con el consecutivo del
 * formato actual o con un número heredado de formato antiguo. Los contratos nuevos siguen numerándose
 * como siempre y nunca repiten un número migrado.
 */
class ContratoMigradoTest extends ContratoPruebaBase {

    private static final String MIGRADOS = URL + "/migrados";

    private Map<String, Object> migrado(int anio, Integer consecutivo, String numeroHeredado) {
        Map<String, Object> m = minimo();
        m.put("anio", anio);
        if (consecutivo != null) {
            m.put("consecutivo", consecutivo);
        }
        if (numeroHeredado != null) {
            m.put("numeroHeredado", numeroHeredado);
        }
        return m;
    }

    private ResultActions migrar(int anio, Integer consecutivo, String numeroHeredado) throws Exception {
        return enviar("POST", MIGRADOS, migrado(anio, consecutivo, numeroHeredado));
    }

    private long id(ResultActions r) throws Exception {
        return json.readTree(r.andReturn().getResponse().getContentAsString()).get("id").asLong();
    }

    private int ultimoConsecutivo(int anio) {
        return consecutivoRepositorio.findById(new ConsecutivoId(serieOps.getId(), anio))
                .map(ConsecutivoEntity::getUltimoNumero).orElse(0);
    }

    @Test
    void unContratoNuevoSigueElConsecutivo() throws Exception {
        assertThat(crearContrato(minimo()).get("numero").asText()).isEqualTo("6.1-17.13/001");
        assertThat(crearContrato(minimo()).get("numero").asText()).isEqualTo("6.1-17.13/002");
    }

    @Test
    void unMigradoConNumeroCorrectoNoSeDuplicaYElSiguienteContinuaDespues() throws Exception {
        crearContratoId(minimo()); // 001
        migrar(ANIO, 50, null).andExpect(status().isCreated())
                .andExpect(jsonPath("$.numero").value("6.1-17.13/050"))
                .andExpect(jsonPath("$.consecutivo").value(50))
                .andExpect(jsonPath("$.numeroHeredado").value(nullValue()))
                .andExpect(jsonPath("$.estado").value("EN_TRAMITE"));
        assertThat(ultimoConsecutivo(ANIO)).isEqualTo(50);

        assertThat(crearContrato(minimo()).get("numero").asText()).as("continúa después del migrado").isEqualTo("6.1-17.13/051");

        migrar(ANIO, 50, null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value("Ya existe el contrato 6.1-17.13/050 de " + ANIO));
        migrar(ANIO, 1, null).andExpect(status().isConflict());

        // Un número menor que el último, que nadie tiene (p. ej. uno del Excel): se registra y no mueve el consecutivo.
        migrar(ANIO, 10, null).andExpect(status().isCreated()).andExpect(jsonPath("$.numero").value("6.1-17.13/010"));
        assertThat(ultimoConsecutivo(ANIO)).isEqualTo(51);
        assertThat(crearContrato(minimo()).get("numero").asText()).isEqualTo("6.1-17.13/052");
    }

    @Test
    void losTiposQueCompartenSerieTampocoRepitenElNumeroMigrado() throws Exception {
        Map<String, Object> pasantia = migrado(ANIO, 7, null);
        pasantia.put("tipoContratoId", this.pasantia.getId());
        enviar("POST", MIGRADOS, pasantia).andExpect(status().isCreated()).andExpect(jsonPath("$.numero").value("6.1-17.3/007"));

        Map<String, Object> judicatura = migrado(ANIO, 7, null);
        judicatura.put("tipoContratoId", this.judicatura.getId());
        enviar("POST", MIGRADOS, judicatura).andExpect(status().isConflict());
    }

    @Test
    void unMigradoConNumeroHeredadoNoConsumeConsecutivo() throws Exception {
        long id = id(migrar(2015, null, "11 de 2015").andExpect(status().isCreated())
                .andExpect(jsonPath("$.numero").value("11 de 2015"))
                .andExpect(jsonPath("$.numeroHeredado").value("11 de 2015"))
                .andExpect(jsonPath("$.consecutivo").value(nullValue()))
                .andExpect(jsonPath("$.anio").value(2015)));
        assertThat(ultimoConsecutivo(2015)).isZero();
        assertThat(consecutivoRepositorio.findById(new ConsecutivoId(serieOps.getId(), 2015))).isEmpty();

        // Los espacios sobrantes se recortan; el resto se guarda tal cual.
        migrar(2024, null, "  6.1-18.1/001-2024 ").andExpect(status().isCreated())
                .andExpect(jsonPath("$.numero").value("6.1-18.1/001-2024"));

        mvc.perform(get(URL + "/" + id)).andExpect(jsonPath("$.numeroHeredado").value("11 de 2015"));
        assertThat(crearContrato(minimo()).get("numero").asText()).isEqualTo("6.1-17.13/001");
    }

    @Test
    void rechazaUnNumeroHeredadoRepetido() throws Exception {
        migrar(2015, null, "11 de 2015").andExpect(status().isCreated());
        migrar(2016, null, "11 de 2015").andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value("Ya existe un contrato con el número heredado 11 de 2015"));
    }

    @Test
    void unNumeroConElFormatoDelSistemaNoEsHeredado() throws Exception {
        migrar(2024, null, "6.1-17.13/007").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value(containsString("regístrelo con su consecutivo")))
                .andExpect(jsonPath("$.errores.numeroHeredado").exists());
        // Una serie que no existe en el sistema sí es un formato antiguo.
        migrar(2014, null, "6-81.2/045").andExpect(status().isCreated());
    }

    @Test
    void llevaElConsecutivoOElNumeroHeredadoUnoDeLosDos() throws Exception {
        migrar(2015, 5, "11 de 2015").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.numeroHeredado").exists());
        migrar(2015, null, null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value(containsString("uno de los dos")));
        migrar(2015, 0, null).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errores.consecutivo").exists());
        migrar(ANIO + 1, 5, null).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errores.anio").exists());
        migrar(1999, 5, null).andExpect(status().isBadRequest());
    }

    @Test
    void laCreacionNormalNoRecibeNumero() throws Exception {
        Map<String, Object> conHeredado = minimo();
        conHeredado.put("numeroHeredado", "11 de 2015");
        enviar("POST", URL, conHeredado).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.numeroHeredado").exists());
        Map<String, Object> conConsecutivo = minimo();
        conConsecutivo.put("consecutivo", 9);
        enviar("POST", URL, conConsecutivo).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.consecutivo").exists());
        assertThat(contratoRepositorio.count()).isZero();
    }

    @Test
    void admiteTiposInactivosPorqueSonContratosHistoricos() throws Exception {
        judicatura.setActivo(false);
        tipoContratoRepositorio.save(judicatura);
        Map<String, Object> m = migrado(2020, 3, null);
        m.put("tipoContratoId", judicatura.getId());
        enviar("POST", MIGRADOS, m).andExpect(status().isCreated()).andExpect(jsonPath("$.numero").value("6.1-17.3/003"));
    }

    @Test
    void soloElAdminRegistraMigrados() throws Exception {
        comoUsuario(laura.getUsuario());
        migrar(2015, null, "11 de 2015").andExpect(status().isForbidden());
        comoUsuario(usuario("vicerrector@unicauca.edu.co", Rol.VICERRECTOR));
        migrar(2015, null, "11 de 2015").andExpect(status().isForbidden());
        assertThat(contratoRepositorio.count()).isZero();
    }

    @Test
    void seBuscaPorElNumeroHeredado() throws Exception {
        long heredado = id(migrar(2015, null, "11 de 2015").andExpect(status().isCreated()));
        long nuevo = crearContratoId(minimo());

        mvc.perform(get(URL).param("numero", "11 de 2015"))
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.contenido[0].id").value(heredado))
                .andExpect(jsonPath("$.contenido[0].numero").value("11 de 2015"))
                .andExpect(jsonPath("$.contenido[0].numeroHeredado").value("11 de 2015"));
        mvc.perform(get(URL).param("numero", "de 2015")).andExpect(jsonPath("$.totalElementos").value(1));
        mvc.perform(get(URL).param("numero", "6.1-17.13/001"))
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.contenido[0].id").value(nuevo));
        mvc.perform(get(URL)).andExpect(jsonPath("$.totalElementos").value(2));
    }

    @Test
    void elTextoBuscaEnElObjetoYEnElNumeroHeredado() throws Exception {
        Map<String, Object> m = migrado(2015, null, "CONV-37829953 de 2015");
        m.put("objeto", "Convenio de cooperación con el museo regional");
        long heredado = id(enviar("POST", MIGRADOS, m).andExpect(status().isCreated()));
        Map<String, Object> conConsecutivo = migrado(ANIO - 1, 4, null);
        conConsecutivo.put("objeto", "Suministro de reactivos para el laboratorio");
        long migrado = id(enviar("POST", MIGRADOS, conConsecutivo).andExpect(status().isCreated()));
        Map<String, Object> otro = minimo();
        otro.put("objeto", "Mantenimiento del laboratorio de suelos");
        long nuevo = crearContratoId(otro);

        // El número heredado completo, parte de él y sin distinguir mayúsculas.
        for (String texto : new String[] { "CONV-37829953 de 2015", "CONV-37829953", "conv-378" }) {
            mvc.perform(get(URL).param("texto", texto))
                    .andExpect(jsonPath("$.totalElementos").value(1))
                    .andExpect(jsonPath("$.contenido[0].id").value(heredado));
        }
        // Una palabra del objeto sigue encontrando contratos normales y migrados.
        mvc.perform(get(URL).param("texto", "LABORATORIO"))
                .andExpect(jsonPath("$.totalElementos").value(2))
                .andExpect(jsonPath("$.contenido[*].id").value(org.hamcrest.Matchers.containsInAnyOrder((int) migrado, (int) nuevo)));
        mvc.perform(get(URL).param("texto", "museo regional"))
                .andExpect(jsonPath("$.contenido[0].id").value(heredado))
                .andExpect(jsonPath("$.totalElementos").value(1));
        // Lo que no está ni en el objeto ni en el número heredado.
        mvc.perform(get(URL).param("texto", "CONV-99999")).andExpect(jsonPath("$.totalElementos").value(0));
        // Los comodines del usuario se escapan: no coinciden con todo.
        mvc.perform(get(URL).param("texto", "%")).andExpect(jsonPath("$.totalElementos").value(0));
        mvc.perform(get(URL).param("texto", "_")).andExpect(jsonPath("$.totalElementos").value(0));
        mvc.perform(get(URL).param("texto", "CONV%2015")).andExpect(jsonPath("$.totalElementos").value(0));
        mvc.perform(get(URL).param("texto", "CONV_37829953")).andExpect(jsonPath("$.totalElementos").value(0));
        // Número y texto juntos se combinan con AND.
        mvc.perform(get(URL).param("numero", "6.1-17.13/001").param("texto", "laboratorio"))
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.contenido[0].id").value(nuevo));
        mvc.perform(get(URL).param("numero", "6.1-17.13/001").param("texto", "CONV-378"))
                .andExpect(jsonPath("$.totalElementos").value(0));
        mvc.perform(get(URL).param("numero", "de 2015").param("texto", "museo"))
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.contenido[0].id").value(heredado));
        mvc.perform(get(URL).param("numero", "de 2015").param("texto", "laboratorio"))
                .andExpect(jsonPath("$.totalElementos").value(0));
    }

    @Test
    void elSireciReportaElNumeroHeredadoTalCual() throws Exception {
        long heredado = id(migrar(2015, null, "11 de 2015").andExpect(status().isCreated()));
        long anterior = id(migrar(ANIO - 1, 3, null).andExpect(status().isCreated()));
        long actual = crearContratoId(minimo());

        assertThat(CalculadoraFilaSireci.numeroReportado(contrato(heredado), ANIO))
                .as("sin el prefijo AN15-: así lo conoce la Contraloría").isEqualTo("11 de 2015");
        assertThat(CalculadoraFilaSireci.numeroReportado(contrato(anterior), ANIO))
                .isEqualTo("AN" + String.format("%02d", (ANIO - 1) % 100) + "-6.1-17.13/003");
        assertThat(CalculadoraFilaSireci.numeroReportado(contrato(actual), ANIO)).isEqualTo("6.1-17.13/001");
    }

    @Test
    void elContratoHeredadoSaleAsiEnLaFilaDelF52() throws Exception {
        // Catálogos que usa el reporte (en las pruebas no se carga data.sql).
        item(CodigoCatalogo.NATURALEZA, "NATURAL", "1", "PERSONA NATURAL");
        item(CodigoCatalogo.NATURALEZA, "JURIDICA", "2", "PERSONA JURÍDICA");
        item(CodigoCatalogo.NATURALEZA, "CONSORCIO_UT", "3", "P JURÍDICA - UNIÓN TEMPORAL o CONSORCIO");
        item(CodigoCatalogo.TIPO_ADICION, "VALOR", "1", "ADICIÓN EN VALOR (DIFERENTE A PRÓRROGAS)");
        item(CodigoCatalogo.TIPO_ADICION, "TIEMPO", "2", "ADICIÓN EN TIEMPO (PRÓRROGAS)");
        item(CodigoCatalogo.TIPO_ADICION, "VALOR_TIEMPO", "3", "ADICIÓN EN VALOR y EN TIEMPO");
        item(CodigoCatalogo.TIPO_ADICION, "SIN_ADICION", "4", "NO SE HA ADICIONADO NI EN VALOR y EN TIEMPO");
        String numero = "CONV-07 de " + ANIO;
        Map<String, Object> m = completo();
        m.put("numeroHeredado", numero);
        long id = id(enviar("POST", MIGRADOS, m).andExpect(status().isCreated()));
        designarSupervisor(id);
        registrarDocumentosBase(id);
        Map<String, Object> suscrito = completo();
        suscrito.put("fechaSuscripcion", fecha(1, 2));
        enviar("PUT", URL + "/" + id, suscrito).andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("SUSCRITO"))
                .andExpect(jsonPath("$.numero").value(numero));

        String periodo = "/api/reportes-sireci/" + ANIO + "/1";
        mvc.perform(post(periodo)).andExpect(status().isOk()).andExpect(jsonPath("$.contratos").value(1));
        mvc.perform(get(periodo)).andExpect(status().isOk())
                .andExpect(jsonPath("$.filas[0].contratoId").value(id))
                .andExpect(jsonPath("$.filas[0].numeroContrato").value(numero));
    }

    private ContratoEntity contrato(long id) {
        return contratoRepositorio.findConDetalleById(id).orElseThrow();
    }
}
