package co.edu.unicauca.contratacionvri.garantia;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

import co.edu.unicauca.contratacionvri.catalogo.accesoADatos.modelos.CatalogoItemEntity;
import co.edu.unicauca.contratacionvri.catalogo.accesoADatos.modelos.CodigoCatalogo;
import co.edu.unicauca.contratacionvri.contrato.ContratoPruebaBase;
import co.edu.unicauca.contratacionvri.garantia.accesoADatos.modelos.RiesgoAseguradoEntity;
import co.edu.unicauca.contratacionvri.garantia.accesoADatos.modelos.TipoGarantiaEntity;
import co.edu.unicauca.contratacionvri.garantia.accesoADatos.repositorios.RiesgoAseguradoRepositorio;
import co.edu.unicauca.contratacionvri.garantia.accesoADatos.repositorios.TipoGarantiaRepositorio;
import co.edu.unicauca.contratacionvri.usuario.accesoADatos.modelos.Rol;

/**
 * Tipo de garantía y riesgos asegurados del SIRECI en las pólizas, y los GET de las dos listas. Las
 * pruebas no cargan data.sql: cada una asegura las filas que usa (las tablas de las listas no se
 * limpian entre pruebas, porque ninguna otra prueba las toca).
 */
class PolizaGarantiaTest extends ContratoPruebaBase {

    @Autowired
    private TipoGarantiaRepositorio tiposGarantia;

    @Autowired
    private RiesgoAseguradoRepositorio riesgos;

    private CatalogoItemEntity mundial;
    private TipoGarantiaEntity poliza;
    private TipoGarantiaEntity fiducia;
    private RiesgoAseguradoEntity cumplimiento;
    private RiesgoAseguradoEntity seriedadYCumplimiento;
    private RiesgoAseguradoEntity sinInformacion;

    @BeforeEach
    void listas() {
        mundial = item(CodigoCatalogo.ASEGURADORA, "SEGUROS_MUNDIAL", null, "SEGUROS MUNDIAL");
        fiducia = tipo(2, "FIDUCIA MERCANTIL EN GARANTÍA");
        poliza = tipo(1, "PÓLIZA");
        sinInformacion = riesgo(RiesgoAseguradoEntity.CODIGO_SIN_INFORMACION,
                "NO SE DILIGENCIA INFORMACIÓN PARA ESTE FORMULARIO EN ESTE PERÍODO DE REPORTE");
        seriedadYCumplimiento = riesgo(12, "SERIEDAD D LA OFERTA + CUMPLIMIENTO");
        cumplimiento = riesgo(2, "CUMPLIMIENTO");
    }

    private TipoGarantiaEntity tipo(int codigo, String nombre) {
        return tiposGarantia.findAll().stream().filter(t -> t.getCodigo() == codigo).findFirst()
                .orElseGet(() -> tiposGarantia.save(new TipoGarantiaEntity(codigo, nombre)));
    }

    private RiesgoAseguradoEntity riesgo(int codigo, String nombre) {
        return riesgos.findAll().stream().filter(r -> r.getCodigo() == codigo).findFirst()
                .orElseGet(() -> riesgos.save(new RiesgoAseguradoEntity(codigo, nombre)));
    }

    private Map<String, Object> peticion(String numero, Long tipoGarantiaId, Long riesgoAseguradoId) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("numero", numero);
        p.put("aseguradoraId", mundial.getId());
        p.put("vigenciaHasta", fecha(12, 31));
        if (tipoGarantiaId != null) {
            p.put("tipoGarantiaId", tipoGarantiaId);
        }
        if (riesgoAseguradoId != null) {
            p.put("riesgoAseguradoId", riesgoAseguradoId);
        }
        return p;
    }

    private String polizas(long contrato) {
        return URL + "/" + contrato + "/polizas";
    }

    private long idDe(ResultActions r) throws Exception {
        return json.readTree(r.andReturn().getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    void creaUnaPolizaSinTipoDeGarantiaNiRiesgos() throws Exception {
        long c = crearContratoId(minimo());
        enviar("POST", polizas(c), peticion("CU-001", null, null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipoGarantiaId").value(nullValue()))
                .andExpect(jsonPath("$.tipoGarantiaEtiqueta").value(nullValue()))
                .andExpect(jsonPath("$.riesgoAseguradoId").value(nullValue()))
                .andExpect(jsonPath("$.riesgoAseguradoEtiqueta").value(nullValue()));
    }

    @Test
    void creaUnaPolizaConTipoDeGarantiaYRiesgos() throws Exception {
        long c = crearContratoId(minimo());
        enviar("POST", polizas(c), peticion("CU-001", poliza.getId(), seriedadYCumplimiento.getId()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipoGarantiaId").value(poliza.getId()))
                .andExpect(jsonPath("$.tipoGarantiaEtiqueta").value("1 PÓLIZA"))
                .andExpect(jsonPath("$.riesgoAseguradoId").value(seriedadYCumplimiento.getId()))
                .andExpect(jsonPath("$.riesgoAseguradoEtiqueta").value("12 SERIEDAD D LA OFERTA + CUMPLIMIENTO"));

        mvc.perform(get(polizas(c)))
                .andExpect(jsonPath("$[0].tipoGarantiaEtiqueta").value("1 PÓLIZA"))
                .andExpect(jsonPath("$[0].riesgoAseguradoEtiqueta").value("12 SERIEDAD D LA OFERTA + CUMPLIMIENTO"));
    }

    @Test
    void editaParaAgregarCambiarYQuitarElTipoDeGarantiaYLosRiesgos() throws Exception {
        long c = crearContratoId(minimo());
        long id = idDe(enviar("POST", polizas(c), peticion("CU-001", null, null)).andExpect(status().isCreated()));
        String url = polizas(c) + "/" + id;

        enviar("PUT", url, peticion("CU-001", poliza.getId(), cumplimiento.getId())).andExpect(status().isOk())
                .andExpect(jsonPath("$.tipoGarantiaEtiqueta").value("1 PÓLIZA"))
                .andExpect(jsonPath("$.riesgoAseguradoEtiqueta").value("2 CUMPLIMIENTO"));

        enviar("PUT", url, peticion("CU-001", fiducia.getId(), seriedadYCumplimiento.getId())).andExpect(status().isOk())
                .andExpect(jsonPath("$.tipoGarantiaEtiqueta").value("2 FIDUCIA MERCANTIL EN GARANTÍA"))
                .andExpect(jsonPath("$.riesgoAseguradoId").value(seriedadYCumplimiento.getId()));

        // Formulario completo: lo que no se envía queda vacío.
        enviar("PUT", url, peticion("CU-001", null, null)).andExpect(status().isOk())
                .andExpect(jsonPath("$.tipoGarantiaId").value(nullValue()))
                .andExpect(jsonPath("$.riesgoAseguradoId").value(nullValue()));
    }

    @Test
    void rechazaUnTipoDeGarantiaOUnRiesgoQueNoExiste() throws Exception {
        long c = crearContratoId(minimo());
        enviar("POST", polizas(c), peticion("CU-001", 999999L, null))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("El tipo de garantía con id 999999 no existe"))
                .andExpect(jsonPath("$.errores.tipoGarantiaId").exists());
        enviar("POST", polizas(c), peticion("CU-001", null, 999999L))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("La combinación de riesgos asegurados con id 999999 no existe"))
                .andExpect(jsonPath("$.errores.riesgoAseguradoId").exists());
        enviar("POST", polizas(c), peticion("CU-001", 0L, null)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.tipoGarantiaId").exists());

        long id = idDe(enviar("POST", polizas(c), peticion("CU-001", poliza.getId(), cumplimiento.getId()))
                .andExpect(status().isCreated()));
        enviar("PUT", polizas(c) + "/" + id, peticion("CU-001", poliza.getId(), 999999L))
                .andExpect(status().isBadRequest());
        mvc.perform(get(polizas(c))).andExpect(jsonPath("$[0].riesgoAseguradoId").value(cumplimiento.getId()));
    }

    @Test
    void elCodigoSinInformacionNoSeAceptaEnUnaPoliza() throws Exception {
        long c = crearContratoId(minimo());
        enviar("POST", polizas(c), peticion("CU-001", null, sinInformacion.getId()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value(containsString("no es un riesgo")))
                .andExpect(jsonPath("$.errores.riesgoAseguradoId").exists());
    }

    @Test
    void lasListasOrdenanPorCodigoYLaDeRiesgosNoTraeElSinInformacion() throws Exception {
        mvc.perform(get("/api/tipos-garantia")).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].codigo", contains(1, 2)))
                .andExpect(jsonPath("$[0].nombre").value("PÓLIZA"))
                .andExpect(jsonPath("$[0].etiqueta").value("1 PÓLIZA"));
        mvc.perform(get("/api/riesgos-asegurados")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].codigo", contains(2, 12)))
                .andExpect(jsonPath("$[1].etiqueta").value("12 SERIEDAD D LA OFERTA + CUMPLIMIENTO"));

        mvc.perform(get("/api/tipos-garantia/" + fiducia.getId())).andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value(2));
        mvc.perform(get("/api/riesgos-asegurados/" + sinInformacion.getId())).andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value(RiesgoAseguradoEntity.CODIGO_SIN_INFORMACION));
        mvc.perform(get("/api/tipos-garantia/999999")).andExpect(status().isNotFound());
        mvc.perform(get("/api/riesgos-asegurados/999999")).andExpect(status().isNotFound());
    }

    @Test
    void lasListasLasLeenLosTresRolesPeroNoSeEscriben() throws Exception {
        comoUsuario(usuario("vicerrector@unicauca.edu.co", Rol.VICERRECTOR));
        mvc.perform(get("/api/riesgos-asegurados")).andExpect(status().isOk());
        comoUsuario(laura.getUsuario());
        mvc.perform(get("/api/tipos-garantia")).andExpect(status().isOk());

        comoUsuario(usuarioPruebas);
        enviar("POST", "/api/tipos-garantia", Map.of("codigo", 7, "nombre", "OTRA")).andExpect(status().isMethodNotAllowed());
    }
}
