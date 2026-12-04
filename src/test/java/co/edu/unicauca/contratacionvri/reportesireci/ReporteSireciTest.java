package co.edu.unicauca.contratacionvri.reportesireci;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;

import co.edu.unicauca.contratacionvri.catalogo.accesoADatos.modelos.CatalogoItemEntity;
import co.edu.unicauca.contratacionvri.catalogo.accesoADatos.modelos.CodigoCatalogo;
import co.edu.unicauca.contratacionvri.comun.utilidades.DigitoVerificacionDian;
import co.edu.unicauca.contratacionvri.contrato.ContratoPruebaBase;
import co.edu.unicauca.contratacionvri.contrato.fachadaServicios.servicios.CalculadoraResumen;
import co.edu.unicauca.contratacionvri.reportesireci.accesoADatos.modelos.IdentificacionSireci;
import co.edu.unicauca.contratacionvri.usuario.accesoADatos.modelos.Rol;

/** Reporte SIRECI F5.2: generación por periodo, columnas calculadas, Excel con JasperReports y permisos. */
class ReporteSireciTest extends ContratoPruebaBase {

    private static final String REPORTES = "/api/reportes-sireci";
    private static final int MES = LocalDate.now(ZoneId.of("America/Bogota")).getMonthValue();
    private static final String PERIODO = REPORTES + "/" + ANIO + "/" + MES;

    private CatalogoItemEntity adicionEnTiempo;

    @BeforeEach
    void catalogosSireci() {
        item(CodigoCatalogo.NATURALEZA, "NATURAL", "1", "PERSONA NATURAL");
        item(CodigoCatalogo.NATURALEZA, "JURIDICA", "2", "PERSONA JURÍDICA");
        item(CodigoCatalogo.NATURALEZA, "CONSORCIO_UT", "3", "P JURÍDICA - UNIÓN TEMPORAL o CONSORCIO");
        item(CodigoCatalogo.TIPO_ADICION, "VALOR", "1", "ADICIÓN EN VALOR (DIFERENTE A PRÓRROGAS)");
        adicionEnTiempo = item(CodigoCatalogo.TIPO_ADICION, "TIEMPO", "2", "ADICIÓN EN TIEMPO (PRÓRROGAS)");
        item(CodigoCatalogo.TIPO_ADICION, "VALOR_TIEMPO", "3", "ADICIÓN EN VALOR y EN TIEMPO");
        item(CodigoCatalogo.TIPO_ADICION, "SIN_ADICION", "4", "NO SE HA ADICIONADO NI EN VALOR y EN TIEMPO");
    }

    /** Contrato suscrito el 2 de enero e iniciado el 5, con la fecha pactada indicada (o sin ella). */
    private long contratoEnEjecucion(String fechaPactada) throws Exception {
        Map<String, Object> m = completo();
        m.put("fechaSuscripcion", fecha(1, 2));
        m.put("fechaInicio", fecha(1, 5));
        long id = crearSuscritoId(m);
        if (fechaPactada != null) {
            // Al crear el contrato aún no hay fecha de inicio: la pactada se registra después.
            m.put("fechaTerminacionPactada", fechaPactada);
            enviar("PUT", URL + "/" + id, m).andExpect(status().isOk());
        }
        return id;
    }

    private JsonNode generar(String url) throws Exception {
        return json.readTree(mvc.perform(post(url)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private JsonNode primeraFila() throws Exception {
        return json.readTree(mvc.perform(get(PERIODO)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString())
                .get("filas").get(0);
    }

    @Test
    void generaElPeriodoYGuardaUnaFilaPorContratoSuscrito() throws Exception {
        long id = contratoEnEjecucion(fecha(5, 4));
        crearContratoId(minimo()); // en trámite: no se reporta

        JsonNode generado = generar(PERIODO);
        assertThat(generado.get("contratos").asLong()).isEqualTo(1);
        assertThat(generado.get("advertencias")).isEmpty();
        assertThat(generado.get("fechaCorte").asText()).isEqualTo(LocalDate.of(ANIO, MES, 1).withDayOfMonth(
                LocalDate.of(ANIO, MES, 1).lengthOfMonth()).toString());
        assertThat(reporteSireciRepositorio.count()).isEqualTo(1);

        JsonNode f = primeraFila();
        assertThat(f.get("contratoId").asLong()).isEqualTo(id);
        assertThat(f.get("numeroContrato").asText()).isEqualTo("6.1-17.13/001");
        assertThat(f.get("fechaSuscripcion").asText()).isEqualTo(fecha(1, 2));
        assertThat(f.get("ordenadorNombre").asText()).isEqualTo("FRANCISCO JOSE PINO CORREA");
        assertThat(f.get("ordenadorCedula").asText()).isEqualTo("76314448");
        assertThat(f.get("ordenadorCargo").asText()).isEqualTo("Vicerrector de Investigaciones");
        assertThat(f.get("vecesReportado").asInt()).isEqualTo(1);
        assertThat(f.get("vecesReportadoTexto").asText()).isEqualTo("1 PRIMER VEZ");
        assertThat(f.get("claseContrato").asText()).isEqualTo("23 PRESTACIÓN DE SERVICIOS");
        assertThat(f.get("valorInicial").decimalValue()).isEqualByComparingTo("10000000");
        assertThat(f.get("recursosDeConvenioTexto").asText()).isEqualTo("2 NO");
        assertThat(f.get("entidadNit").isNull()).isTrue();
        assertThat(f.get("contratistaNaturaleza").asText()).isEqualTo("1 PERSONA NATURAL");

        JsonNode contratista = f.get("contratista");
        String dvAna = String.valueOf(DigitoVerificacionDian.calcular("1061111111"));
        assertThat(contratista.get("tipoIdentificacion").asText()).isEqualTo("3 CÉDULA DE CIUDADANÍA");
        assertThat(contratista.get("cedulaRut").asText()).isEqualTo("1061111111");
        assertThat(contratista.get("nit").isNull()).isTrue();
        assertThat(contratista.get("dv").asText()).isEqualTo(dvAna);
        assertThat(contratista.get("dvTexto").asText()).isEqualTo((Integer.parseInt(dvAna) + 1) + " DV " + dvAna);
        assertThat(contratista.get("nombre").asText()).isEqualTo("Ana María Gómez López");

        assertThat(f.get("tipoSeguimiento").asText()).isEqualTo("2 SUPERVISOR");
        assertThat(f.get("interventor").get("tipoIdentificacion").asText()).isEqualTo(IdentificacionSireci.SIN_SEGUIMIENTO);
        assertThat(f.get("interventor").get("nombre").isNull()).isTrue();
        assertThat(f.get("supervisor").get("cedulaRut").asText()).isEqualTo("1062222222");
        assertThat(f.get("supervisor").get("nombre").asText()).isEqualTo("Pedro Pérez");

        assertThat(f.get("plazoDias").asInt()).isEqualTo(120);
        assertThat(f.get("tipoAnticipo").asText()).isEqualTo("3 NO PACTADOS");
        assertThat(f.get("valorAnticipo").decimalValue()).isEqualByComparingTo("0");
        assertThat(f.get("tipoAdicion").asText()).isEqualTo("4 NO SE HA ADICIONADO NI EN VALOR y EN TIEMPO");
        assertThat(f.get("adicionesValor").decimalValue()).isEqualByComparingTo("0");
        assertThat(f.get("adicionesDias").asInt()).isZero();
        assertThat(f.get("fechaInicio").asText()).isEqualTo(fecha(1, 5));
        assertThat(f.get("fechaTerminacion").asText()).isEqualTo(fecha(5, 4));
        assertThat(f.get("fechaLiquidacion").isNull()).isTrue();
        LocalDate corte = LocalDate.parse(generado.get("fechaCorte").asText());
        long transcurridos = Math.min(120, java.time.temporal.ChronoUnit.DAYS.between(LocalDate.of(ANIO, 1, 5), corte) + 1);
        assertThat(f.get("avanceFisicoProgramado").decimalValue()).isEqualByComparingTo(
                java.math.BigDecimal.valueOf(transcurridos * 100).divide(java.math.BigDecimal.valueOf(120), 2, java.math.RoundingMode.HALF_UP));
        assertThat(f.get("avanceFisicoReal").decimalValue()).isEqualByComparingTo("0");
        assertThat(f.get("observaciones").isNull()).isTrue();

        mvc.perform(get(REPORTES)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].anio").value(ANIO))
                .andExpect(jsonPath("$[0].mes").value(MES))
                .andExpect(jsonPath("$[0].contratos").value(1));
    }

    @Test
    void lasVecesReportadoSumanLasPreviasYRegenerarNoLasCuentaDosVeces() throws Exception {
        long id = contratoEnEjecucion(fecha(5, 4));
        enviar("PUT", URL + "/" + id + "/sireci", Map.of(
                "observacionesSireci", "SALDO A FAVOR DE UNICAUCA POR: $8.617.560", "vecesReportadoPrevias", 44))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numero").value("6.1-17.13/001"))
                .andExpect(jsonPath("$.vecesReportadoPrevias").value(44));

        generar(PERIODO);
        generar(PERIODO); // regenerar reemplaza las filas del periodo
        assertThat(reporteSireciRepositorio.count()).isEqualTo(1);

        JsonNode f = primeraFila();
        assertThat(f.get("vecesReportado").asInt()).isEqualTo(45);
        assertThat(f.get("vecesReportadoTexto").asText()).isEqualTo("45 CUARENTA Y CINCO VECES");
        assertThat(f.get("observaciones").asText()).isEqualTo("SALDO A FAVOR DE UNICAUCA POR: $8.617.560");

        mvc.perform(get(URL + "/" + id + "/sireci")).andExpect(status().isOk())
                .andExpect(jsonPath("$.vecesReportadoEnSistema").value(1));
    }

    @Test
    void cadaPeriodoGeneradoSumaUnaVez() throws Exception {
        Assumptions.assumeTrue(MES > 1, "en enero no hay un mes anterior del mismo año con el contrato suscrito");
        contratoEnEjecucion(fecha(12, 20));
        generar(REPORTES + "/" + ANIO + "/" + (MES - 1));
        generar(PERIODO);
        assertThat(primeraFila().get("vecesReportado").asInt()).isEqualTo(2);
    }

    /**
     * El reporte de febrero, generado cuando ya hay datos de marzo, muestra los contratos como estaban
     * al 28 de febrero: sin el pago ni la adición de marzo, y sin la fecha de inicio de marzo.
     */
    @Test
    void elPeriodoNoIncluyeLoOcurridoDespuesDelCorte() throws Exception {
        Assumptions.assumeTrue(MES > 3, "hace falta que marzo ya haya pasado para generar febrero con datos de marzo");
        long id = contratoEnEjecucion(fecha(5, 4));
        pagar(id, 1_000_000, fecha(2, 10));
        pagar(id, 2_000_000, fecha(3, 10));
        enviar("POST", URL + "/" + id + "/modificaciones", Map.of(
                "tipoAdicionId", adicionEnTiempo.getId(), "dias", 10, "fecha", fecha(3, 10)))
                .andExpect(status().isCreated());

        Map<String, Object> m = completo();
        m.put("fechaSuscripcion", fecha(2, 20));
        m.put("fechaInicio", fecha(3, 2));
        crearSuscritoId(m);

        String febrero = REPORTES + "/" + ANIO + "/2";
        assertThat(generar(febrero).get("contratos").asLong()).isEqualTo(2);
        JsonNode filas = json.readTree(mvc.perform(get(febrero)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).get("filas");

        JsonNode enEjecucion = filas.get(0);
        assertThat(enEjecucion.get("numeroContrato").asText()).isEqualTo("6.1-17.13/001");
        // Solo el pago de febrero: 1.000.000 de 10.000.000.
        assertThat(enEjecucion.get("avanceFisicoReal").decimalValue()).isEqualByComparingTo("10");
        // La adición de marzo no existía: plazo de 120 días, sin adición.
        assertThat(enEjecucion.get("tipoAdicion").asText()).isEqualTo("4 NO SE HA ADICIONADO NI EN VALOR y EN TIEMPO");
        assertThat(enEjecucion.get("adicionesDias").asInt()).isZero();
        long transcurridos = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.of(ANIO, 1, 5), LocalDate.of(ANIO, 2, 28)) + 1;
        assertThat(enEjecucion.get("avanceFisicoProgramado").decimalValue()).isEqualByComparingTo(
                java.math.BigDecimal.valueOf(transcurridos * 100).divide(java.math.BigDecimal.valueOf(120), 2, java.math.RoundingMode.HALF_UP));
        assertThat(enEjecucion.get("fechaInicio").asText()).isEqualTo(fecha(1, 5));

        // Suscrito en febrero e iniciado en marzo: se reporta, pero sin fecha de inicio.
        JsonNode porIniciar = filas.get(1);
        assertThat(porIniciar.get("numeroContrato").asText()).isEqualTo("6.1-17.13/002");
        assertThat(porIniciar.get("fechaSuscripcion").asText()).isEqualTo(fecha(2, 20));
        assertThat(porIniciar.get("fechaInicio").isNull()).isTrue();
        assertThat(porIniciar.get("avanceFisicoProgramado").decimalValue()).isEqualByComparingTo("0");
    }

    @Test
    void sinFechaPactadaReportaLaSugeridaYAvisa() throws Exception {
        contratoEnEjecucion(null);
        JsonNode generado = generar(PERIODO);

        LocalDate sugerida = CalculadoraResumen.sumarDiasComerciales(LocalDate.of(ANIO, 1, 5), 120);
        assertThat(generado.get("advertencias")).hasSize(1);
        assertThat(generado.get("advertencias").get(0).asText()).contains("6.1-17.13/001", "sugerida");
        assertThat(primeraFila().get("fechaTerminacion").asText()).isEqualTo(sugerida.toString());
    }

    @Test
    void reglasDelPeriodo() throws Exception {
        LocalDate siguiente = LocalDate.now(ZoneId.of("America/Bogota")).plusMonths(1);
        mvc.perform(post(REPORTES + "/" + siguiente.getYear() + "/" + siguiente.getMonthValue()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value(Matchers.containsString("periodo futuro")));
        mvc.perform(post(REPORTES + "/" + ANIO + "/13")).andExpect(status().isBadRequest());

        contratoEnEjecucion(fecha(5, 4));
        generar(PERIODO);
        // Un periodo anterior al último generado no se puede generar.
        mvc.perform(post(REPORTES + "/" + (ANIO - 1) + "/12"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value(Matchers.containsString("solo se puede volver a generar el último")));

        mvc.perform(get(REPORTES + "/" + (ANIO - 1) + "/11")).andExpect(status().isNotFound());
        mvc.perform(get(REPORTES + "/" + (ANIO - 1) + "/11/excel")).andExpect(status().isNotFound());
    }

    @Test
    void elExcelSaleDeLaPlantillaJasper() throws Exception {
        contratoEnEjecucion(fecha(5, 4));
        generar(PERIODO);

        byte[] excel = mvc.perform(get(PERIODO + "/excel"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .andExpect(header().string("Content-Disposition", Matchers.containsString(
                        String.format("SIRECI-F5.2-%d-%02d.xlsx", ANIO, MES))))
                .andReturn().getResponse().getContentAsByteArray();

        Map<String, String> partes = descomprimir(excel);
        assertThat(partes.get("xl/workbook.xml")).contains("F5.2 GESTIÓN CONTRACTUAL");
        String textos = partes.get("xl/sharedStrings.xml");
        assertThat(textos).contains("NÚMERO DE CONTRATO", "OBSERVACIONES", "6.1-17.13/001", "1 PRIMER VEZ",
                "Ana María Gómez López", IdentificacionSireci.SIN_SEGUIMIENTO);
    }

    @Test
    void permisos() throws Exception {
        long id = contratoEnEjecucion(fecha(5, 4));
        generar(PERIODO);

        comoUsuario(laura.getUsuario());
        mvc.perform(get(REPORTES)).andExpect(status().isForbidden());
        mvc.perform(post(PERIODO)).andExpect(status().isForbidden());
        // El abogado sí ve y edita los datos SIRECI de su contrato.
        mvc.perform(get(URL + "/" + id + "/sireci")).andExpect(status().isOk());

        comoUsuario(carlos.getUsuario());
        mvc.perform(get(URL + "/" + id + "/sireci")).andExpect(status().isForbidden());

        comoUsuario(usuario("vicerrector@unicauca.edu.co", Rol.VICERRECTOR));
        mvc.perform(get(PERIODO)).andExpect(status().isOk());
        mvc.perform(get(PERIODO + "/excel")).andExpect(status().isOk());
        mvc.perform(post(PERIODO)).andExpect(status().isForbidden());
    }

    @Test
    void fechaTerminacionPactadaEnElContrato() throws Exception {
        long id = crearContratoId(completo());
        Map<String, Object> m = completo();
        m.put("fechaTerminacionPactada", fecha(5, 4));
        enviar("PUT", URL + "/" + id, m).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("La fecha de terminación pactada exige la fecha de inicio"));

        long enEjecucion = contratoEnEjecucion(null);
        Map<String, Object> antes = completo();
        antes.put("fechaSuscripcion", fecha(1, 2));
        antes.put("fechaInicio", fecha(1, 5));
        antes.put("fechaTerminacionPactada", fecha(1, 4));
        enviar("PUT", URL + "/" + enEjecucion, antes).andExpect(status().isBadRequest());

        antes.put("fechaTerminacionPactada", fecha(5, 4));
        enviar("PUT", URL + "/" + enEjecucion, antes).andExpect(status().isOk())
                .andExpect(jsonPath("$.fechaTerminacionPactada").value(fecha(5, 4)))
                .andExpect(jsonPath("$.resumen.fechaTerminacionPactadaSugerida").value(
                        CalculadoraResumen.sumarDiasComerciales(LocalDate.of(ANIO, 1, 5), 120).toString()));
    }

    private static Map<String, String> descomprimir(byte[] xlsx) throws IOException {
        Map<String, String> partes = new HashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(xlsx))) {
            for (ZipEntry e = zip.getNextEntry(); e != null; e = zip.getNextEntry()) {
                partes.put(e.getName(), new String(zip.readAllBytes(), StandardCharsets.UTF_8));
            }
        }
        return partes;
    }
}
