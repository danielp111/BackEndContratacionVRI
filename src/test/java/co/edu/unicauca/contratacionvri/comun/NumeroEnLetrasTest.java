package co.edu.unicauca.contratacionvri.comun;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import co.edu.unicauca.contratacionvri.comun.utilidades.NumeroEnLetras;

class NumeroEnLetrasTest {

    /** Los valores de la columna F del formulario F5.2 entregado por la VRI, y otros con apócope o centenas. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "1|1 PRIMER VEZ",
            "2|2 DOS VECES",
            "10|10 DIEZ VECES",
            "16|16 DIECISÉIS VECES",
            "21|21 VEINTIÚN VECES",
            "23|23 VEINTITRÉS VECES",
            "26|26 VEINTISÉIS VECES",
            "29|29 VEINTINUEVE VECES",
            "31|31 TREINTA Y UN VECES",
            "45|45 CUARENTA Y CINCO VECES",
            "100|100 CIEN VECES",
            "101|101 CIENTO UN VECES",
            "121|121 CIENTO VEINTIÚN VECES"
    })
    void vecesSireci(int veces, String esperado) {
        assertThat(NumeroEnLetras.vecesSireci(veces)).isEqualTo(esperado);
    }

    @Test
    void letras() {
        assertThat(NumeroEnLetras.letras(0)).isEqualTo("CERO");
        assertThat(NumeroEnLetras.letras(1)).isEqualTo("UNO");
        assertThat(NumeroEnLetras.letras(515)).isEqualTo("QUINIENTOS QUINCE");
        assertThat(NumeroEnLetras.letras(1000)).isEqualTo("MIL");
        assertThat(NumeroEnLetras.letras(21_001)).isEqualTo("VEINTIÚN MIL UNO");
        assertThat(NumeroEnLetras.vecesSireci(null)).isNull();
    }
}
