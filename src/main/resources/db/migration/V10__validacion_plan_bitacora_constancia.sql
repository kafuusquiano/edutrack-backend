-- Ciclo completo de la práctica:
--  · registro_horas: cada registro lo aprueba o rechaza la empresa, el supervisor o la coordinación.
--    Las horas ya existentes quedan APROBADAS para no alterar las prácticas en curso.
--  · planes_practica: objetivos y actividades acordados, aprobados por la coordinación
--  · informes_semanales: bitácora del estudiante, revisada por el supervisor
--  · constancias: certificado de prácticas con código de verificación público

ALTER TABLE `registro_horas`
  ADD COLUMN `estado` varchar(15) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'PENDIENTE',
  ADD COLUMN `revisado_por` bigint DEFAULT NULL,
  ADD COLUMN `revisado_en` datetime(6) DEFAULT NULL,
  ADD COLUMN `comentario_revision` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  ADD CONSTRAINT `fk_registro_horas_revisor` FOREIGN KEY (`revisado_por`) REFERENCES `usuarios` (`id`),
  ADD KEY `idx_registro_horas_estado` (`solicitud_id`, `estado`);

UPDATE `registro_horas` SET `estado` = 'APROBADO', `revisado_en` = `creado_en`;

CREATE TABLE `planes_practica` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `institucion_id` bigint NOT NULL,
  `solicitud_id` bigint NOT NULL,
  `objetivos` text COLLATE utf8mb4_unicode_ci NOT NULL,
  `actividades` text COLLATE utf8mb4_unicode_ci NOT NULL,
  `horario` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `estado` varchar(15) COLLATE utf8mb4_unicode_ci NOT NULL,
  `observacion` varchar(1000) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `actualizado_por` bigint DEFAULT NULL,
  `revisado_por` bigint DEFAULT NULL,
  `revisado_en` datetime(6) DEFAULT NULL,
  `creado_en` datetime(6) NOT NULL,
  `actualizado_en` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_plan_solicitud` (`solicitud_id`),
  CONSTRAINT `fk_planes_solicitud` FOREIGN KEY (`solicitud_id`) REFERENCES `solicitudes` (`id`),
  CONSTRAINT `fk_planes_actualizado_por` FOREIGN KEY (`actualizado_por`) REFERENCES `usuarios` (`id`),
  CONSTRAINT `fk_planes_revisado_por` FOREIGN KEY (`revisado_por`) REFERENCES `usuarios` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `informes_semanales` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `institucion_id` bigint NOT NULL,
  `solicitud_id` bigint NOT NULL,
  `semana_inicio` date NOT NULL,
  `actividades` text COLLATE utf8mb4_unicode_ci NOT NULL,
  `aprendizajes` text COLLATE utf8mb4_unicode_ci,
  `dificultades` text COLLATE utf8mb4_unicode_ci,
  `estado` varchar(15) COLLATE utf8mb4_unicode_ci NOT NULL,
  `comentario` varchar(1000) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `revisado_por` bigint DEFAULT NULL,
  `revisado_en` datetime(6) DEFAULT NULL,
  `creado_en` datetime(6) NOT NULL,
  `actualizado_en` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_informe_semana` (`solicitud_id`, `semana_inicio`),
  CONSTRAINT `fk_informes_solicitud` FOREIGN KEY (`solicitud_id`) REFERENCES `solicitudes` (`id`),
  CONSTRAINT `fk_informes_revisado_por` FOREIGN KEY (`revisado_por`) REFERENCES `usuarios` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Los datos de la constancia se copian al emitirla: el certificado no cambia aunque luego cambien los registros
CREATE TABLE `constancias` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `institucion_id` bigint NOT NULL,
  `solicitud_id` bigint NOT NULL,
  `codigo` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL,
  `estudiante_nombre` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `estudiante_carrera` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `institucion_nombre` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `empresa_nombre` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `supervisor_nombre` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `fecha_inicio` date NOT NULL,
  `fecha_fin` date NOT NULL,
  `horas_aprobadas` int NOT NULL,
  `promedio_evaluacion` decimal(3,2) DEFAULT NULL,
  `emitida_en` datetime(6) NOT NULL,
  `anulada_en` datetime(6) DEFAULT NULL,
  `motivo_anulacion` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_constancia_codigo` (`codigo`),
  UNIQUE KEY `uk_constancia_solicitud` (`solicitud_id`),
  CONSTRAINT `fk_constancias_solicitud` FOREIGN KEY (`solicitud_id`) REFERENCES `solicitudes` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Motivo del rechazo o la cancelación de una práctica (se comunica al estudiante)
ALTER TABLE `solicitudes`
  ADD COLUMN `motivo_estado` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL;
