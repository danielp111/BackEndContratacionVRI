package co.edu.unicauca.contratacionvri.contrato.fachadaServicios.servicios;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;

import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.ContratoEntity;
import co.edu.unicauca.contratacionvri.contrato.fachadaServicios.DTORespuesta.ResumenContratoDTORespuesta;

/**
 * Fórmulas de los campos calculados del contrato (ver "Campos calculados" en CLAUDE.md). Sin acceso
 * a la base: recibe los totales de modificaciones y pagos y la fecha de hoy, para poder probarla.
 */
public final class CalculadoraResumen {

    private static final BigDecimal CIEN = BigDecimal.valueOf(100);
    private static final int DECIMALES = 2;

    private CalculadoraResumen() {
    }

    /** Totales del detalle de un contrato. */
    public record Totales(BigDecimal adicionesValor, int adicionesDias, BigDecimal pagos, long cantidadPagos) {

        public static final Totales VACIOS = new Totales(BigDecimal.ZERO, 0, BigDecimal.ZERO, 0);
    }

    /** Resumen a hoy, con todo lo registrado (expediente y listados). */
    public static ResumenContratoDTORespuesta calcular(ContratoEntity c, Totales t, LocalDate hoy) {
        return calcular(c, t, hoy, false);
    }

    /**
     * Resumen a una fecha de corte (reporte SIRECI): los totales ya deben traer solo pagos y adiciones
     * hasta el corte, y una terminación posterior al corte no cuenta (el avance programado no es 100).
     */
    public static ResumenContratoDTORespuesta calcularAlCorte(ContratoEntity c, Totales t, LocalDate corte) {
        return calcular(c, t, corte, true);
    }

    private static ResumenContratoDTORespuesta calcular(ContratoEntity c, Totales t, LocalDate hoy, boolean alCorte) {
        ResumenContratoDTORespuesta r = new ResumenContratoDTORespuesta();
        BigDecimal valorInicial = c.getValorInicial();
        BigDecimal anticipo = c.getPresupuesto().getValorAnticipo() == null ? BigDecimal.ZERO : c.getPresupuesto().getValorAnticipo();
        BigDecimal valorFinal = valorInicial == null ? null : valorInicial.add(t.adicionesValor());
        Integer plazoTotal = c.getPlazoDias() == null ? null : c.getPlazoDias() + t.adicionesDias();

        r.setValorInicial(valorInicial);
        r.setAdicionesValor(t.adicionesValor());
        r.setValorFinal(valorFinal);
        r.setPlazoDias(c.getPlazoDias());
        r.setAdicionesDias(t.adicionesDias());
        r.setPlazoTotal(plazoTotal);
        r.setTipoAdicion(tipoAdicion(t));
        r.setValorAnticipo(anticipo);
        r.setPagosAcumulados(t.pagos());
        r.setPagosRegistrados(t.cantidadPagos());
        r.setNumeroPagosPactados(c.getNumeroPagos());

        if (valorFinal != null) {
            r.setSaldo(valorFinal.subtract(t.pagos()).subtract(anticipo));
            if (valorFinal.signum() > 0) {
                r.setAvanceFisicoReal(porcentaje(t.pagos(), valorFinal));
                r.setAvancePresupuestalReal(porcentaje(t.pagos().add(anticipo), valorFinal));
            }
        }
        if (valorFinal != null && plazoTotal != null && plazoTotal > 0) {
            BigDecimal valorDiario = valorFinal.divide(BigDecimal.valueOf(plazoTotal), DECIMALES, RoundingMode.HALF_UP);
            r.setValorDiario(valorDiario);
            if (valorFinal.signum() > 0) {
                // pagos ÷ valor diario, calculado sin redondear el valor diario.
                r.setDiasEjecutados(t.pagos().multiply(BigDecimal.valueOf(plazoTotal)).divide(valorFinal, DECIMALES, RoundingMode.HALF_UP));
            }
        }

        LocalDate terminacion = c.getFechaTerminacion();
        if (alCorte && terminacion != null && terminacion.isAfter(hoy)) {
            terminacion = null;
        }
        BigDecimal programado = avanceProgramado(c.getFechaInicio(), terminacion, plazoTotal, hoy);
        r.setAvanceFisicoProgramado(programado);
        r.setAvancePresupuestalProgramado(programado);

        LocalDate estimada = c.getFechaInicio() == null || plazoTotal == null ? null : c.getFechaInicio().plusDays(plazoTotal - 1L);
        r.setFechaTerminacionEstimada(c.getFechaTerminacion() == null ? estimada : null);
        r.setFechaTerminacionPactadaSugerida(c.getFechaInicio() == null || plazoTotal == null || plazoTotal <= 0 ? null
                : sumarDiasComerciales(c.getFechaInicio(), plazoTotal));
        LocalDate fin = c.getFechaTerminacion() != null ? c.getFechaTerminacion() : estimada;
        r.setSemestreFinalizacion(fin == null ? null : fin.getYear() + "-" + (fin.getMonthValue() <= 6 ? 1 : 2));
        return r;
    }

    /** Sin inicio: 0. Terminado: 100. En ejecución: días transcurridos (incluido el de hoy) sobre el plazo total. */
    private static BigDecimal avanceProgramado(LocalDate inicio, LocalDate terminacion, Integer plazoTotal, LocalDate hoy) {
        if (plazoTotal == null || plazoTotal <= 0) {
            return null;
        }
        if (inicio == null) {
            return BigDecimal.ZERO.setScale(DECIMALES);
        }
        if (terminacion != null) {
            return CIEN.setScale(DECIMALES);
        }
        long transcurridos = Math.max(0, Math.min(plazoTotal, ChronoUnit.DAYS.between(inicio, hoy) + 1));
        return porcentaje(BigDecimal.valueOf(transcurridos), BigDecimal.valueOf(plazoTotal));
    }

    /**
     * Último día de un plazo de {@code dias} días que empieza en {@code inicio}, contado en meses
     * comerciales de 30 días (año de 360): el día 31 cuenta como 30 y, si el resultado cae en un día
     * que el mes no tiene (30 de febrero), se toma el último día del mes. Ej.: inicio 16/01/2026 y 90 días → 15/04/2026.
     */
    public static LocalDate sumarDiasComerciales(LocalDate inicio, int dias) {
        long base = inicio.getYear() * 360L + (inicio.getMonthValue() - 1) * 30L + (Math.min(inicio.getDayOfMonth(), 30) - 1);
        long fin = base + dias - 1;
        int anio = (int) Math.floorDiv(fin, 360L);
        int resto = (int) Math.floorMod(fin, 360L);
        int mes = resto / 30 + 1;
        int dia = resto % 30 + 1;
        YearMonth anioMes = YearMonth.of(anio, mes);
        return anioMes.atDay(Math.min(dia, anioMes.lengthOfMonth()));
    }

    private static String tipoAdicion(Totales t) {
        boolean enValor = t.adicionesValor().signum() > 0;
        boolean enTiempo = t.adicionesDias() > 0;
        if (enValor && enTiempo) {
            return "VALOR_TIEMPO";
        }
        if (enValor) {
            return "VALOR";
        }
        return enTiempo ? "TIEMPO" : "SIN_ADICION";
    }

    private static BigDecimal porcentaje(BigDecimal parte, BigDecimal total) {
        return parte.multiply(CIEN).divide(total, DECIMALES, RoundingMode.HALF_UP);
    }
}
