package co.edu.unicauca.contratacionvri;

import java.time.Instant;
import java.util.Date;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.context.annotation.Import;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

import com.fasterxml.jackson.databind.ObjectMapper;

import co.edu.unicauca.contratacionvri.abogado.accesoADatos.repositorios.AbogadoRepositorio;
import co.edu.unicauca.contratacionvri.clasecontrato.accesoADatos.modelos.AmbitoClase;
import co.edu.unicauca.contratacionvri.clasecontrato.accesoADatos.modelos.ClaseContratoEntity;
import co.edu.unicauca.contratacionvri.clasecontrato.accesoADatos.repositorios.ClaseContratoRepositorio;
import co.edu.unicauca.contratacionvri.catalogo.accesoADatos.modelos.CatalogoEntity;
import co.edu.unicauca.contratacionvri.catalogo.accesoADatos.modelos.CatalogoItemEntity;
import co.edu.unicauca.contratacionvri.catalogo.accesoADatos.repositorios.CatalogoItemRepositorio;
import co.edu.unicauca.contratacionvri.catalogo.accesoADatos.repositorios.CatalogoRepositorio;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.repositorios.ContratoCdpRepositorio;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.repositorios.ContratoObservacionRepositorio;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.repositorios.ContratoRepositorio;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.repositorios.ContratoRpRepositorio;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.repositorios.ContratoSeguimientoRepositorio;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.repositorios.ContratoUnspscRepositorio;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.repositorios.ModificacionRepositorio;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.repositorios.PagoRepositorio;
import co.edu.unicauca.contratacionvri.contrato.accesoADatos.repositorios.PolizaRepositorio;
import co.edu.unicauca.contratacionvri.dependencia.accesoADatos.modelos.DependenciaEntity;
import co.edu.unicauca.contratacionvri.dependencia.accesoADatos.repositorios.DependenciaRepositorio;
import co.edu.unicauca.contratacionvri.proyecto.accesoADatos.repositorios.ProyectoRepositorio;
import co.edu.unicauca.contratacionvri.ordenador.accesoADatos.repositorios.OrdenadorGastoRepositorio;
import co.edu.unicauca.contratacionvri.reportesireci.accesoADatos.repositorios.ContratoSireciRepositorio;
import co.edu.unicauca.contratacionvri.reportesireci.accesoADatos.repositorios.ReporteSireciContratoRepositorio;
import co.edu.unicauca.contratacionvri.rubro.accesoADatos.modelos.RubroEntity;
import co.edu.unicauca.contratacionvri.seguridad.ConfiguracionTokens;
import co.edu.unicauca.contratacionvri.rubro.accesoADatos.repositorios.RubroRepositorio;
import co.edu.unicauca.contratacionvri.suspension.accesoADatos.repositorios.SuspensionContratoRepositorio;
import co.edu.unicauca.contratacionvri.tercero.accesoADatos.modelos.PersonaJuridicaEntity;
import co.edu.unicauca.contratacionvri.tercero.accesoADatos.repositorios.TerceroRepositorio;
import co.edu.unicauca.contratacionvri.tipocontrato.accesoADatos.modelos.ConsecutivoEntity;
import co.edu.unicauca.contratacionvri.tipocontrato.accesoADatos.modelos.ConsecutivoId;
import co.edu.unicauca.contratacionvri.tipocontrato.accesoADatos.modelos.SerieDocumentalEntity;
import co.edu.unicauca.contratacionvri.tipocontrato.accesoADatos.modelos.TipoContratoEntity;
import co.edu.unicauca.contratacionvri.tipocontrato.accesoADatos.repositorios.ConsecutivoRepositorio;
import co.edu.unicauca.contratacionvri.tipocontrato.accesoADatos.repositorios.SerieDocumentalRepositorio;
import co.edu.unicauca.contratacionvri.tipocontrato.accesoADatos.repositorios.TipoContratoRepositorio;
import co.edu.unicauca.contratacionvri.usuario.accesoADatos.modelos.Rol;
import co.edu.unicauca.contratacionvri.usuario.accesoADatos.modelos.UsuarioEntity;
import co.edu.unicauca.contratacionvri.usuario.accesoADatos.repositorios.UsuarioRepositorio;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base de las pruebas de integración: deja la base H2 vacía antes de cada prueba y trae utilidades.
 * Cada petición de {@link #mvc} lleva el token local de {@link #usuarioPruebas} (un ADMIN que se crea
 * antes de cada prueba), salvo que la prueba envíe su propio Authorization, cambie de usuario con
 * {@link #comoUsuario} o use {@link #anonimo()}.
 */
@SpringBootTest
@Import(RelojPruebas.class)
public abstract class PruebaIntegracionBase {

    /** Correo del ADMIN con el que corren las pruebas. */
    protected static final String CORREO_ADMIN_PRUEBAS = "admin.pruebas@unicauca.edu.co";

    protected MockMvc mvc;

    /** El ADMIN con el que corren las pruebas (se recrea antes de cada una). */
    protected UsuarioEntity usuarioPruebas;

    /** Token que se envía por defecto; null = ninguno. */
    private String tokenActual;

    /** Correo del usuario de {@link #tokenActual}. */
    private String correoActual;

    @Autowired
    private WebApplicationContext contexto;

    @Value("${vri.auth.tokens-locales.clave}")
    private String claveTokens;

    @Value("${vri.auth.google.client-id}")
    private String clientId;

    @Autowired
    protected ObjectMapper json;

    @Autowired
    protected ContratoRepositorio contratoRepositorio;

    @Autowired
    protected ContratoObservacionRepositorio observacionRepositorio;

    @Autowired
    protected PagoRepositorio pagoRepositorio;

    @Autowired
    protected SuspensionContratoRepositorio suspensionRepositorioBase;

    @Autowired
    protected ModificacionRepositorio modificacionRepositorio;

    @Autowired
    protected ContratoSeguimientoRepositorio seguimientoRepositorio;

    @Autowired
    private ContratoCdpRepositorio cdpRepositorio;

    @Autowired
    private ContratoRpRepositorio rpRepositorio;

    @Autowired
    private ContratoUnspscRepositorio unspscRepositorio;

    @Autowired
    private PolizaRepositorio polizaRepositorio;

    @Autowired
    protected ReporteSireciContratoRepositorio reporteSireciRepositorio;

    @Autowired
    protected ContratoSireciRepositorio contratoSireciRepositorio;

    @Autowired
    protected AbogadoRepositorio abogadoRepositorio;

    @Autowired
    protected UsuarioRepositorio usuarioRepositorio;

    @Autowired
    protected CatalogoItemRepositorio catalogoRepositorio;

    @Autowired
    protected CatalogoRepositorio catalogosRepositorio;

    @Autowired
    protected DependenciaRepositorio dependenciaRepositorio;

    @Autowired
    protected TerceroRepositorio terceroRepositorio;

    @Autowired
    protected ProyectoRepositorio proyectoRepositorio;

    @Autowired
    protected OrdenadorGastoRepositorio ordenadorGastoRepositorio;

    @Autowired
    protected RubroRepositorio rubroRepositorio;

    @Autowired
    protected ClaseContratoRepositorio claseContratoRepositorio;

    @Autowired
    protected ConsecutivoRepositorio consecutivoRepositorio;

    @Autowired
    private TransactionTemplate transaccionPruebas;

    @Autowired
    protected TipoContratoRepositorio tipoContratoRepositorio;

    @Autowired
    protected SerieDocumentalRepositorio serieRepositorio;

    @BeforeEach
    void limpiarBase() {
        // Primero las tablas que referencian a las demás: los contratos (su presupuesto se borra en
        // cascada) apuntan a casi todos los maestros; consecutivo y tipo_contrato apuntan a la serie,
        // proyecto a persona_natural (director) y las personas jurídicas a las naturales (representante).
        reporteSireciRepositorio.deleteAll();
        contratoSireciRepositorio.deleteAll();
        observacionRepositorio.deleteAll();
        suspensionRepositorioBase.deleteAll();
        pagoRepositorio.deleteAll();
        modificacionRepositorio.deleteAll();
        seguimientoRepositorio.deleteAll();
        cdpRepositorio.deleteAll();
        rpRepositorio.deleteAll();
        unspscRepositorio.deleteAll();
        polizaRepositorio.deleteAll();
        contratoRepositorio.deleteAll();
        rubroRepositorio.deleteAll();
        claseContratoRepositorio.deleteAll();
        consecutivoRepositorio.deleteAll();
        tipoContratoRepositorio.deleteAll();
        serieRepositorio.deleteAll();
        ordenadorGastoRepositorio.deleteAll();
        proyectoRepositorio.deleteAll();
        terceroRepositorio.deleteAll(terceroRepositorio.findAll().stream()
                .filter(PersonaJuridicaEntity.class::isInstance).toList());
        terceroRepositorio.deleteAll();
        abogadoRepositorio.deleteAll();
        usuarioRepositorio.deleteAll();
        catalogoRepositorio.deleteAll();
        catalogosRepositorio.deleteAll();
        dependenciaRepositorio.deleteAll();

        usuarioPruebas = usuario(CORREO_ADMIN_PRUEBAS, Rol.ADMIN);
        tokenActual = token(CORREO_ADMIN_PRUEBAS);
        correoActual = CORREO_ADMIN_PRUEBAS;
        mvc = MockMvcBuilders.webAppContextSetup(contexto)
                .apply(springSecurity())
                .defaultRequest(get("/").with(this::tokenPorDefecto))
                .build();
    }

    private org.springframework.mock.web.MockHttpServletRequest tokenPorDefecto(
            org.springframework.mock.web.MockHttpServletRequest peticion) {
        if (tokenActual != null && peticion.getHeader(HttpHeaders.AUTHORIZATION) == null) {
            peticion.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + tokenActual);
        }
        return peticion;
    }

    /** Las peticiones siguientes van con el token de este usuario. */
    protected void comoUsuario(UsuarioEntity usuario) {
        tokenActual = token(usuario.getCorreo());
        correoActual = usuario.getCorreo();
    }

    /** Las peticiones van con el ADMIN de las pruebas (no se cambió de usuario). */
    protected boolean vaComoAdminDePruebas() {
        return CORREO_ADMIN_PRUEBAS.equals(correoActual);
    }

    /** Para una petición sin token: {@code mvc.perform(get(url).with(anonimo()))}. */
    protected static RequestPostProcessor anonimo() {
        return peticion -> {
            peticion.removeHeader(HttpHeaders.AUTHORIZATION);
            return peticion;
        };
    }

    /** Token local válido (como el de herramientas/token-local.py) para el correo, por 1 hora. */
    protected String token(String correo) {
        return token(new JWTClaimsSet.Builder()
                .issuer(ConfiguracionTokens.EMISOR_LOCAL)
                .audience(clientId)
                .subject("local:" + correo)
                .claim("email", correo)
                .claim("email_verified", true)
                .claim("hd", correo.substring(correo.indexOf('@') + 1))
                .issueTime(new Date())
                .expirationTime(Date.from(Instant.now().plusSeconds(3600)))
                .build());
    }

    /** Firma unos claims cualesquiera con la clave local (para probar tokens vencidos, de otro dominio...). */
    protected String token(JWTClaimsSet claims) {
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
            jwt.sign(new MACSigner(claveTokens.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            return jwt.serialize();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    protected String clientIdPruebas() {
        return clientId;
    }

    protected UsuarioEntity usuario(String correo, Rol rol) {
        UsuarioEntity u = new UsuarioEntity();
        u.setCorreo(correo);
        u.setNombre("Usuario " + correo);
        u.setRol(rol);
        u.setActivo(true);
        return usuarioRepositorio.save(u);
    }

    /** El catálogo con ese código; lo crea si no existe. */
    protected CatalogoEntity catalogo(String codigo) {
        return catalogosRepositorio.findByCodigo(codigo)
                .orElseGet(() -> catalogosRepositorio.save(new CatalogoEntity(codigo, "Catálogo " + codigo)));
    }

    /** Ítem activo del catálogo (que se crea si no existe), con su código mnemónico y su código SIRECI. */
    protected CatalogoItemEntity item(String codigoCatalogo, String codigo, String codigoSireci, String nombre) {
        CatalogoItemEntity i = new CatalogoItemEntity(catalogo(codigoCatalogo), codigo, nombre);
        i.setCodigoSireci(codigoSireci);
        i.setActivo(true);
        return catalogoRepositorio.save(i);
    }

    protected RubroEntity rubro(String codigo, String nombre) {
        RubroEntity r = new RubroEntity();
        r.setCodigo(codigo);
        r.setNombre(nombre);
        r.setActivo(true);
        return rubroRepositorio.save(r);
    }

    protected ClaseContratoEntity clase(AmbitoClase ambito, int codigo, String nombre) {
        return claseContratoRepositorio.save(new ClaseContratoEntity(ambito, codigo, nombre));
    }

    protected SerieDocumentalEntity serie(String codigo) {
        SerieDocumentalEntity s = new SerieDocumentalEntity();
        s.setCodigo(codigo);
        s.setActivo(true);
        return serieRepositorio.save(s);
    }

    protected TipoContratoEntity tipoContrato(String nombre, SerieDocumentalEntity serie) {
        TipoContratoEntity t = new TipoContratoEntity();
        t.setNombre(nombre);
        t.setSerie(serie);
        t.setActivo(true);
        return tipoContratoRepositorio.save(t);
    }

    /**
     * Deja el consecutivo de la serie en el año con el último número indicado. Dentro de una
     * transacción y con getReferenceById: una serie cargada fuera de la transacción llegaría
     * "detached" y Hibernate rechazaría guardar el consecutivo.
     */
    protected void consecutivo(SerieDocumentalEntity serie, int anio, int ultimoNumero) {
        transaccionPruebas.executeWithoutResult(estado -> {
            ConsecutivoEntity c = consecutivoRepositorio.findById(new ConsecutivoId(serie.getId(), anio))
                    .orElseGet(() -> new ConsecutivoEntity(serieRepositorio.getReferenceById(serie.getId()), anio));
            c.setUltimoNumero(ultimoNumero);
            consecutivoRepositorio.save(c);
        });
    }

    protected DependenciaEntity dependencia(String nombre) {
        DependenciaEntity d = new DependenciaEntity();
        d.setNombre(nombre);
        d.setActivo(true);
        return dependenciaRepositorio.save(d);
    }

    /** Hace POST, espera 201 y devuelve el id creado ("id", o "idProyecto" en proyectos). */
    protected long crear(String url, Object peticion) throws Exception {
        String cuerpo = mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(peticion)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        var respuesta = json.readTree(cuerpo);
        return (respuesta.has("id") ? respuesta.get("id") : respuesta.get("idProyecto")).asLong();
    }
}
