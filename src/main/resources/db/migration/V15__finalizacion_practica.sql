-- Quién finalizó la práctica y cuándo: el correo al estudiante lo detalla y los recordatorios de evaluación
-- cuentan los días desde el cierre. Las prácticas finalizadas antes de este cambio toman la fecha de su constancia.
ALTER TABLE `solicitudes`
  ADD COLUMN `finalizada_en` datetime(6) DEFAULT NULL,
  ADD COLUMN `finalizada_por_id` bigint DEFAULT NULL,
  ADD CONSTRAINT `fk_solicitudes_finalizada_por` FOREIGN KEY (`finalizada_por_id`) REFERENCES `usuarios` (`id`) ON DELETE SET NULL;

UPDATE `solicitudes` s
  JOIN `constancias` c ON c.`solicitud_id` = s.`id`
  SET s.`finalizada_en` = c.`emitida_en`
  WHERE s.`estado` = 'FINALIZADA' AND s.`finalizada_en` IS NULL;
