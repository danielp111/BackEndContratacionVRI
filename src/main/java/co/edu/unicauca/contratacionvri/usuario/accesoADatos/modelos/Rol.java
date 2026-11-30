package co.edu.unicauca.contratacionvri.usuario.accesoADatos.modelos;

/** Rol del usuario; decide sus permisos (ver "Roles y permisos" en CLAUDE.md). */
public enum Rol {
    /** Administrador financiero: usuarios, maestros, catálogos y todos los contratos (pagos y cierre incluidos). */
    ADMIN,
    /** Lista, crea y modifica solo sus contratos (contrato.responsable_id). */
    ABOGADO,
    /** Vicerrector de Investigaciones: por ahora solo lectura. */
    VICERRECTOR
}
