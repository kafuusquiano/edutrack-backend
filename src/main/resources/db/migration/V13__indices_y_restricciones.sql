-- Índices para las consultas más frecuentes y una restricción que el código ya asumía:
--  · códigos: se buscan por email + tipo en cada login con 2FA, verificación y recuperación
--  · notificaciones: la campana cuenta las no leídas del usuario; los avisos borran por enlace
--  · auditoría: actividad por usuario (exportación ARCO y anonimización)
--  · solicitudes: KPIs y tareas programadas filtran por estado
--  · evaluaciones: una sola por práctica y tipo (antes solo lo verificaba el service)

CREATE INDEX `idx_codigos_email_tipo` ON `codigos_verificacion` (`email`, `tipo`, `usado`);
CREATE INDEX `idx_notificaciones_usuario_leida` ON `notificaciones` (`usuario_id`, `leida`);
CREATE INDEX `idx_notificaciones_enlace` ON `notificaciones` (`enlace`);
CREATE INDEX `idx_log_auditoria_usuario` ON `log_auditoria` (`usuario`, `fecha`);
CREATE INDEX `idx_solicitudes_estado` ON `solicitudes` (`institucion_id`, `estado`);
ALTER TABLE `evaluaciones` ADD CONSTRAINT `uk_evaluacion_solicitud_tipo` UNIQUE (`solicitud_id`, `tipo`);
