-- Multi-institución: cada registro pertenece a una institución (cliente de la plataforma).
-- Los datos existentes se asignan a la institución por defecto "Institución Demo" (código DEMO).
-- codigos_verificacion queda fuera: se usa antes del login y se busca por email (único global).

CREATE TABLE `instituciones` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `nombre` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `codigo` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `horas_requeridas` int NOT NULL,
  `activa` bit(1) NOT NULL,
  `creado_en` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_instituciones_codigo` (`codigo`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO `instituciones` (`id`, `nombre`, `codigo`, `horas_requeridas`, `activa`, `creado_en`)
VALUES (1, 'Institución Demo', 'DEMO', 480, b'1', NOW(6));

-- usuarios
ALTER TABLE `usuarios` ADD COLUMN `institucion_id` bigint NULL;
UPDATE `usuarios` SET `institucion_id` = 1;
ALTER TABLE `usuarios` MODIFY `institucion_id` bigint NOT NULL,
  ADD CONSTRAINT `fk_usuarios_institucion` FOREIGN KEY (`institucion_id`) REFERENCES `instituciones` (`id`);

-- empresas (el RUC pasa a ser único por institución)
ALTER TABLE `empresas` ADD COLUMN `institucion_id` bigint NULL;
UPDATE `empresas` SET `institucion_id` = 1;
ALTER TABLE `empresas` MODIFY `institucion_id` bigint NOT NULL,
  ADD CONSTRAINT `fk_empresas_institucion` FOREIGN KEY (`institucion_id`) REFERENCES `instituciones` (`id`),
  DROP INDEX `UKd6avi1g5t06l7qo67kj8ty2j2`,
  ADD CONSTRAINT `uk_empresas_institucion_ruc` UNIQUE (`institucion_id`, `ruc`);

-- convenios
ALTER TABLE `convenios` ADD COLUMN `institucion_id` bigint NULL;
UPDATE `convenios` SET `institucion_id` = 1;
ALTER TABLE `convenios` MODIFY `institucion_id` bigint NOT NULL,
  ADD CONSTRAINT `fk_convenios_institucion` FOREIGN KEY (`institucion_id`) REFERENCES `instituciones` (`id`);

-- solicitudes
ALTER TABLE `solicitudes` ADD COLUMN `institucion_id` bigint NULL;
UPDATE `solicitudes` SET `institucion_id` = 1;
ALTER TABLE `solicitudes` MODIFY `institucion_id` bigint NOT NULL,
  ADD CONSTRAINT `fk_solicitudes_institucion` FOREIGN KEY (`institucion_id`) REFERENCES `instituciones` (`id`);

-- documentos
ALTER TABLE `documentos` ADD COLUMN `institucion_id` bigint NULL;
UPDATE `documentos` SET `institucion_id` = 1;
ALTER TABLE `documentos` MODIFY `institucion_id` bigint NOT NULL,
  ADD CONSTRAINT `fk_documentos_institucion` FOREIGN KEY (`institucion_id`) REFERENCES `instituciones` (`id`);

-- evaluaciones
ALTER TABLE `evaluaciones` ADD COLUMN `institucion_id` bigint NULL;
UPDATE `evaluaciones` SET `institucion_id` = 1;
ALTER TABLE `evaluaciones` MODIFY `institucion_id` bigint NOT NULL,
  ADD CONSTRAINT `fk_evaluaciones_institucion` FOREIGN KEY (`institucion_id`) REFERENCES `instituciones` (`id`);

-- registro_horas
ALTER TABLE `registro_horas` ADD COLUMN `institucion_id` bigint NULL;
UPDATE `registro_horas` SET `institucion_id` = 1;
ALTER TABLE `registro_horas` MODIFY `institucion_id` bigint NOT NULL,
  ADD CONSTRAINT `fk_registro_horas_institucion` FOREIGN KEY (`institucion_id`) REFERENCES `instituciones` (`id`);

-- notificaciones
ALTER TABLE `notificaciones` ADD COLUMN `institucion_id` bigint NULL;
UPDATE `notificaciones` SET `institucion_id` = 1;
ALTER TABLE `notificaciones` MODIFY `institucion_id` bigint NOT NULL,
  ADD CONSTRAINT `fk_notificaciones_institucion` FOREIGN KEY (`institucion_id`) REFERENCES `instituciones` (`id`);

-- asistente_config
ALTER TABLE `asistente_config` ADD COLUMN `institucion_id` bigint NULL;
UPDATE `asistente_config` SET `institucion_id` = 1;
ALTER TABLE `asistente_config` MODIFY `institucion_id` bigint NOT NULL,
  ADD CONSTRAINT `fk_asistente_config_institucion` FOREIGN KEY (`institucion_id`) REFERENCES `instituciones` (`id`);

-- log_auditoria
ALTER TABLE `log_auditoria` ADD COLUMN `institucion_id` bigint NULL;
UPDATE `log_auditoria` SET `institucion_id` = 1;
ALTER TABLE `log_auditoria` MODIFY `institucion_id` bigint NOT NULL,
  ADD CONSTRAINT `fk_log_auditoria_institucion` FOREIGN KEY (`institucion_id`) REFERENCES `instituciones` (`id`);
