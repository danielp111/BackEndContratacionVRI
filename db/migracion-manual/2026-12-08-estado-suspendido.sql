-- =============================================================================================
-- MIGRACIÓN MANUAL (MySQL 8): suspensiones del contrato.
--
-- La tabla nueva suspension_contrato la crea Hibernate con ddl-auto=update: no necesita este script.
--
-- Lo que sí necesita: EstadoContrato ganó SUSPENDIDO, y el CHECK que Hibernate creó sobre
-- contrato.estado al crear la tabla (con ddl-auto=update no lo actualiza) lo rechaza ("Check
-- constraint 'contrato_chk_1' is violated"). Se quita el CHECK: el estado lo escribe solo el sistema,
-- desde el enum, y así otro estado futuro no exige otra migración. Una base NUEVA no necesita este
-- script, porque Hibernate crea el CHECK ya con SUSPENDIDO.
--
-- Cómo usarlo:  mysql -uroot -p contratacion_vri < db/migracion-manual/2026-12-08-estado-suspendido.sql
-- Busca el CHECK por su contenido, así sirve aunque en su base tenga otro nombre.
-- =============================================================================================

SET @chk := (
    SELECT tc.CONSTRAINT_NAME
    FROM information_schema.TABLE_CONSTRAINTS tc
    JOIN information_schema.CHECK_CONSTRAINTS cc USING (CONSTRAINT_SCHEMA, CONSTRAINT_NAME)
    WHERE tc.CONSTRAINT_SCHEMA = DATABASE() AND tc.TABLE_NAME = 'contrato'
      AND cc.CHECK_CLAUSE LIKE '%EN_EJECUCION%'
    LIMIT 1);
SET @sql := IF(@chk IS NULL, 'SELECT ''contrato.estado no tiene CHECK: nada que hacer''',
               CONCAT('ALTER TABLE contrato DROP CHECK `', @chk, '`'));
PREPARE paso FROM @sql;
EXECUTE paso;
DEALLOCATE PREPARE paso;

-- Verificación: no debe quedar ningún CHECK sobre contrato.estado.
SELECT tc.CONSTRAINT_NAME
FROM information_schema.TABLE_CONSTRAINTS tc
JOIN information_schema.CHECK_CONSTRAINTS cc USING (CONSTRAINT_SCHEMA, CONSTRAINT_NAME)
WHERE tc.CONSTRAINT_SCHEMA = DATABASE() AND tc.TABLE_NAME = 'contrato' AND cc.CHECK_CLAUSE LIKE '%EN_EJECUCION%';
