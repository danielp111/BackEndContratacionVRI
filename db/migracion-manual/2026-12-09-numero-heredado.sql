-- Número heredado de los contratos migrados (feature-numero-heredado).
--
-- Los contratos y convenios firmados antes del sistema con un número de formato antiguo ("11 de 2015",
-- "6.1-18.1/001-2024") guardan ese número en contrato.numero_heredado y no tienen consecutivo.
--
-- Hibernate (ddl-auto=update) crea la columna numero_heredado y su llave única, pero no cambia la
-- obligatoriedad de una columna existente: consecutivo era NOT NULL y debe admitir nulo. Una base
-- nueva no necesita este script. Es idempotente.

ALTER TABLE contrato MODIFY consecutivo INT NULL;

-- Por si la base se migra antes de arrancar la versión nueva del backend (Hibernate los crearía igual).
SET @existe_columna = (SELECT COUNT(*) FROM information_schema.columns
                       WHERE table_schema = DATABASE() AND table_name = 'contrato' AND column_name = 'numero_heredado');
SET @sql = IF(@existe_columna = 0, 'ALTER TABLE contrato ADD COLUMN numero_heredado VARCHAR(60) NULL', 'SELECT 1');
PREPARE paso FROM @sql;
EXECUTE paso;
DEALLOCATE PREPARE paso;

SET @existe_llave = (SELECT COUNT(*) FROM information_schema.statistics
                     WHERE table_schema = DATABASE() AND table_name = 'contrato' AND index_name = 'uk_contrato_numero_heredado');
SET @sql = IF(@existe_llave = 0, 'ALTER TABLE contrato ADD CONSTRAINT uk_contrato_numero_heredado UNIQUE (numero_heredado)', 'SELECT 1');
PREPARE paso FROM @sql;
EXECUTE paso;
DEALLOCATE PREPARE paso;
