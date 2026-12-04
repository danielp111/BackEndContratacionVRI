package co.edu.unicauca.contratacionvri.reportesireci;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.ContratoEntity;
import co.edu.unicauca.contratacionvri.contrato.fachadaServicios.servicios.CalculadoraResumen;
import co.edu.unicauca.contratacionvri.reportesireci.accesoADatos.modelos.FilaF52;
import co.edu.unicauca.contratacionvri.reportesireci.accesoADatos.modelos.IdentificacionSireci;
import co.edu.unicauca.contratacionvri.reportesireci.fachadaServicios.servicios.CalculadoraFilaSireci;
import co.edu.unicauca.contratacionvri.tipocontrato.accesoADatos.modelos.SerieDocumentalEntity;

/** Cálculos del reporte que no necesitan base de datos. */
class CalculadoraFilaSireciTest {

    /**
     * Fecha de terminación pactada sugerida (meses de 30 días). La primera es la del contrato
     * 6.1-17.13/259 en el formulario F5.2 de la VRI; con 990 días el formulario trae otra fecha
     * (2026-12-24): por eso la sugerencia no reemplaza la fecha que registra el abogado.
     */
    @ParameterizedTest
    @CsvSource({
            "2024-08-14, 120, 2024-12-13",
            "2026-01-16, 90, 2026-04-15",
            "2024-04-08, 990, 2027-01-07",
            "2026-09-14, 99, 2026-12-22",
            // El 31 cuenta como 30 y el 30 de febrero pasa al último día del mes.
            "2026-01-31, 30, 2026-02-28",
            "2026-03-01, 1, 2026-03-01"
    })
    void sumarDiasComerciales(LocalDate inicio, int dias, LocalDate esperada) {
        assertThat(CalculadoraResumen.sumarDiasComerciales(inicio, dias)).isEqualTo(esperada);
    }

    @Test
    void numeroReportadoConPrefijoDeAnioAnterior() {
        SerieDocumentalEntity serie = new SerieDocumentalEntity();
        serie.setCodigo("6.1-17.13");
        ContratoEntity contrato = new ContratoEntity(null, serie, 2025);
        contrato.asignarConsecutivo(23);

        assertThat(CalculadoraFilaSireci.numeroReportado(contrato, 2025)).isEqualTo("6.1-17.13/023");
        assertThat(CalculadoraFilaSireci.numeroReportado(contrato, 2026)).isEqualTo("AN25-6.1-17.13/023");
    }

    @Test
    void textoDelDvConCodigoSireci() {
        IdentificacionSireci i = new IdentificacionSireci();
        i.setDv("0");
        assertThat(i.getDvTexto()).isEqualTo("1 DV 0");
        i.setDv("9");
        assertThat(i.getDvTexto()).isEqualTo("10 DV 9");
        i.setDv(null);
        assertThat(i.getDvTexto()).isNull();

        FilaF52 f = new FilaF52();
        f.setRecursosDeConvenio(true);
        f.setEntidadDv("1");
        assertThat(f.getRecursosDeConvenioTexto()).isEqualTo("1 SI");
        assertThat(f.getEntidadDvTexto()).isEqualTo("2 DV 1");
    }
}
