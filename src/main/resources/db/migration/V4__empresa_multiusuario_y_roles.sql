-- Roles nuevos y empresas con varios usuarios (administrador + supervisores).

-- 1. Roles ADMIN_INSTITUCION y SUPERVISOR_EMPRESA
ALTER TABLE `usuarios`
  MODIFY `rol` enum('ADMIN_INSTITUCION','COORDINADOR','EMPRESA','ESTUDIANTE','SUPERVISOR_EMPRESA')
  COLLATE utf8mb4_unicode_ci DEFAULT NULL;

-- 2. Empresa 1:N usuarios: la relación pasa a usuarios.empresa_id
ALTER TABLE `usuarios` ADD COLUMN `empresa_id` bigint NULL,
  ADD CONSTRAINT `fk_usuarios_empresa` FOREIGN KEY (`empresa_id`) REFERENCES `empresas` (`id`);

UPDATE `usuarios` u JOIN `empresas` e ON e.`usuario_id` = u.`id`
  SET u.`empresa_id` = e.`id`;

ALTER TABLE `empresas`
  DROP FOREIGN KEY `FK18r3jxa6l8a3wi8dngya6kx9t`,
  DROP INDEX `UKa1bdrk80mj5pb9r8emyhgf82n`,
  DROP COLUMN `usuario_id`;

-- 3. Supervisor asignado a cada práctica (opcional)
ALTER TABLE `solicitudes` ADD COLUMN `supervisor_id` bigint NULL,
  ADD CONSTRAINT `fk_solicitudes_supervisor` FOREIGN KEY (`supervisor_id`) REFERENCES `usuarios` (`id`);
