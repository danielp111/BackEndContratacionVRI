package co.edu.unicauca.contratacionvri.suspension.fachadaServicios.DTORespuesta;

import java.time.LocalDate;
import java.time.LocalDateTime;

import co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos.EstadoContrato;

/**
 * Suspensión del contrato. {@code dias}: duración, ambas fechas incluidas. {@code vigente}: la fecha
 * de hoy cae en el periodo. {@code estadoAnterior}: el estado del contrato al empezar la suspensión
 * (vacío mientras no ha empezado). {@code registradaPor}: id del usuario que la registró.
 */
public record SuspensionDTORespuesta(
        Long id,
        Long contratoId,
        LocalDate fechaInicio,
        LocalDate fechaFin,
        long dias,
        String motivo,
        EstadoContrato estadoAnterior,
        boolean vigente,
        LocalDateTime registradaEn,
        Long registradaPor) {
}
