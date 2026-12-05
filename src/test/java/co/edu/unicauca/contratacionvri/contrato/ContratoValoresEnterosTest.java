package co.edu.unicauca.contratacionvri.contrato;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * Los valores en pesos (valor sin IVA, IVA, anticipo, CDP, RP, adición y pago) son enteros: la API
 * rechaza los centavos con 400 y el error en el campo. Los ceros decimales ({@code 1500000.00}) se
 * aceptan porque no cambian el valor.
 */
class ContratoValoresEnterosTest extends ContratoPruebaBase {

    private static final BigDecimal CON_CENTAVOS = new BigDecimal("1500000.50");

    @Test
    void elContratoRechazaValorIvaYAnticipoConDecimales() throws Exception {
        Map<String, Object> peticion = completo();
        peticion.put("valorSinIva", CON_CENTAVOS);
        peticion.put("iva", new BigDecimal("285000.5"));
        presupuestoDe(peticion).put("valorAnticipo", new BigDecimal("100.25"));

        enviar("POST", URL, peticion)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigoError").value("GC-0005"))
                .andExpect(jsonPath("$.errores.valorSinIva").value(
                        "El valor sin IVA debe estar en pesos enteros, sin decimales (máximo 16 dígitos)"))
                .andExpect(jsonPath("$.errores.iva").exists())
                .andExpect(jsonPath("$.errores['presupuesto.valorAnticipo']").exists());

        long id = crearContratoId(minimo());
        Map<String, Object> cambio = completo();
        cambio.put("valorSinIva", CON_CENTAVOS);
        enviar("PUT", URL + "/" + id, cambio)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.valorSinIva").exists());
    }

    @Test
    void losCerosDecimalesSeAceptan() throws Exception {
        Map<String, Object> peticion = completo();
        peticion.put("valorSinIva", new BigDecimal("1500000.00"));
        peticion.put("iva", new BigDecimal("0.0"));
        crearContrato(peticion);
    }

    @Test
    void cdpRpAdicionYPagoRechazanDecimales() throws Exception {
        long id = crearContratoId(minimo());
        String base = URL + "/" + id;

        enviar("POST", base + "/cdp", Map.of("numero", "CDP-1", "valor", CON_CENTAVOS))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.valor").value(
                        "El valor debe estar en pesos enteros, sin decimales (máximo 16 dígitos)"));
        enviar("POST", base + "/rp", Map.of("numero", "RP-1", "valor", CON_CENTAVOS))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.valor").exists());
        enviar("POST", base + "/modificaciones",
                Map.of("tipoAdicionId", 1, "valor", CON_CENTAVOS, "fecha", fecha(6, 1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.valor").value(
                        "El valor de la adición debe estar en pesos enteros, sin decimales (máximo 16 dígitos)"));
        enviar("POST", base + "/pagos", Map.of("valor", CON_CENTAVOS, "fecha", fecha(6, 1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.valor").value(
                        "El valor del pago debe estar en pesos enteros, sin decimales (máximo 16 dígitos)"));

        // El CDP con un valor entero sí se registra.
        enviar("POST", base + "/cdp", Map.of("numero", "CDP-1", "valor", new BigDecimal("1500000.00")))
                .andExpect(status().isCreated());
    }
}
