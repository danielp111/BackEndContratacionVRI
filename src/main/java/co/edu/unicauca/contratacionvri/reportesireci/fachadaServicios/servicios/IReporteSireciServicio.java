package co.edu.unicauca.contratacionvri.reportesireci.fachadaServicios.servicios;

import java.util.List;

import co.edu.unicauca.contratacionvri.reportesireci.fachadaServicios.DTORespuesta.PeriodoSireciDTORespuesta;

/**
 * Reporte SIRECI, formulario 424 F5.2 "Gestión contractual", por periodo (año y mes). Generar calcula
 * la fila de cada contrato vivo en el periodo y la guarda en reporte_sireci_contrato; el Excel se arma
 * después con JasperReports a partir de lo guardado, así que siempre sale igual a lo generado.
 */
public interface IReporteSireciServicio {

    /**
     * Genera (o vuelve a generar) el periodo. Entran los contratos suscritos hasta el último día del mes,
     * no anulados y sin acta final antes del mes. No se puede generar un mes futuro ni uno anterior al
     * último generado (cambiaría las veces reportado de los siguientes): 400.
     */
    PeriodoSireciDTORespuesta generar(int anio, int mes);

    /** Periodos generados, el más reciente primero, sin las filas. */
    List<PeriodoSireciDTORespuesta> listarPeriodos();

    /** El periodo con sus filas; 404 si no se ha generado. */
    PeriodoSireciDTORespuesta consultar(int anio, int mes);

    /** El Excel (.xlsx) del periodo; 404 si no se ha generado. */
    byte[] generarExcel(int anio, int mes);
}
