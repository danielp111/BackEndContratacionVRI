package co.edu.unicauca.contratacionvri.contrato.accesoADatos.modelos;

/**
 * Estado del contrato. Lo calcula el sistema a partir de las fechas (ver
 * {@link ContratoEntity#recalcularEstado(java.time.LocalDate)}): cada estado empieza el día de su fecha, no
 * cuando se registra. Solo ANULADO (acción explícita) y SUSPENDIDO (periodo de suspensión) no salen de las fechas.
 */
public enum EstadoContrato {
    /** Tiene número pero aún no se ha suscrito. */
    EN_TRAMITE,
    /** Tiene fecha de suscripción. Desde aquí entra al reporte SIRECI. */
    SUSCRITO,
    /** Tiene fecha de inicio. */
    EN_EJECUCION,
    /**
     * En un periodo de suspensión (tabla suspension_contrato). Lo pone y lo quita el dominio de
     * suspensiones; al terminar el periodo el contrato vuelve al estado que tenía.
     */
    SUSPENDIDO,
    /** Tiene fecha de terminación. */
    TERMINADO,
    /** Tiene fecha del acta final o de liquidación. */
    LIQUIDADO,
    /** Número asignado que no se usó. Irreversible; el número nunca se reutiliza. */
    ANULADO
}
