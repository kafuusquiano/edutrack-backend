-- Registro interno de incidencias del sistema (errores inesperados, constancias no emitidas, correos no
-- entregados, EduBot caído, tareas programadas fallidas, archivos no eliminados, fallos del login con Google).
-- Sin @TenantId: la plataforma las ve todas y algunas ocurren sin sesión. Se conservan 6 meses.

CREATE TABLE `incidencias` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `codigo` varchar(24) NOT NULL,
  `tipo` varchar(40) NOT NULL,
  `severidad` varchar(10) NOT NULL,
  `institucion_id` bigint DEFAULT NULL,
  `usuario_id` bigint DEFAULT NULL,
  `operacion` varchar(200) DEFAULT NULL,
  `clave` varchar(255) NOT NULL,
  `detalle` varchar(1000) DEFAULT NULL,
  `ocurrido_en` datetime(6) NOT NULL,
  `ocurrencias` int NOT NULL DEFAULT 1,
  `agrupada_en` varchar(24) DEFAULT NULL,
  `correo_estado` varchar(12) NOT NULL,
  `correo_enviado_en` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_incidencias_codigo` (`codigo`),
  KEY `idx_incidencias_clave` (`clave`, `ocurrido_en`),
  KEY `idx_incidencias_ocurrido` (`ocurrido_en`),
  CONSTRAINT `fk_incidencias_usuario` FOREIGN KEY (`usuario_id`) REFERENCES `usuarios` (`id`) ON DELETE SET NULL,
  CONSTRAINT `fk_incidencias_institucion` FOREIGN KEY (`institucion_id`) REFERENCES `instituciones` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
