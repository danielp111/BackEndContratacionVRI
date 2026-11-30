-- Roles del usuario: pasan de ABOGADO, FINANCIERO, ADMIN, CONSULTA a ADMIN (administrador financiero),
-- ABOGADO y VICERRECTOR. Hibernate creó un CHECK con los valores viejos del enum y, con ddl-auto=update,
-- no lo actualiza: sin esta migración, guardar un VICERRECTOR falla.
-- Una base nueva no la necesita. Correr una sola vez sobre la base existente.

-- 1. Quitar el CHECK viejo (en la base de desarrollo se llama usuario_chk_1; verifique el nombre con:
--    SELECT constraint_name, check_clause FROM information_schema.check_constraints
--    WHERE constraint_name LIKE 'usuario%';)
ALTER TABLE usuario DROP CHECK usuario_chk_1;

-- 2. Pasar los roles que desaparecen: FINANCIERO se une al administrador; CONSULTA era solo lectura.
UPDATE usuario SET rol = 'ADMIN' WHERE rol = 'FINANCIERO';
UPDATE usuario SET rol = 'VICERRECTOR' WHERE rol = 'CONSULTA';
