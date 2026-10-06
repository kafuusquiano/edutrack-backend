-- Comunicación con el estudiante:
--  · avisos: comunicados de coordinación, empresa o supervisor a uno o varios estudiantes (con confirmación de lectura)
--  · conversaciones: chat por práctica en dos canales (COORDINACION y EMPRESA), con solicitud de documentos
--  · adjuntos: archivos privados en Cloudinary de un aviso o de un mensaje
--  · notificaciones.enlace: a dónde lleva la notificación al hacer clic

CREATE TABLE `avisos` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `institucion_id` bigint NOT NULL,
  `autor_id` bigint NOT NULL,
  `titulo` varchar(150) COLLATE utf8mb4_unicode_ci NOT NULL,
  `cuerpo` text COLLATE utf8mb4_unicode_ci NOT NULL,
  `alcance` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL,
  `alcance_detalle` varchar(150) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `importante` bit(1) NOT NULL DEFAULT b'0',
  `requiere_accion` bit(1) NOT NULL DEFAULT b'0',
  `fecha_limite` date DEFAULT NULL,
  `creado_en` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_avisos_autor` (`autor_id`, `creado_en`),
  CONSTRAINT `fk_avisos_autor` FOREIGN KEY (`autor_id`) REFERENCES `usuarios` (`id`),
  CONSTRAINT `fk_avisos_institucion` FOREIGN KEY (`institucion_id`) REFERENCES `instituciones` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `aviso_destinatarios` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `institucion_id` bigint NOT NULL,
  `aviso_id` bigint NOT NULL,
  `usuario_id` bigint NOT NULL,
  `leido_en` datetime(6) DEFAULT NULL,
  `completado_en` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_aviso_destinatario` (`aviso_id`, `usuario_id`),
  KEY `idx_aviso_destinatarios_usuario` (`usuario_id`),
  CONSTRAINT `fk_aviso_destinatarios_aviso` FOREIGN KEY (`aviso_id`) REFERENCES `avisos` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_aviso_destinatarios_usuario` FOREIGN KEY (`usuario_id`) REFERENCES `usuarios` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `conversaciones` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `institucion_id` bigint NOT NULL,
  `solicitud_id` bigint NOT NULL,
  `canal` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL,
  `creado_en` datetime(6) NOT NULL,
  `ultimo_mensaje_en` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_conversacion_canal` (`solicitud_id`, `canal`),
  CONSTRAINT `fk_conversaciones_solicitud` FOREIGN KEY (`solicitud_id`) REFERENCES `solicitudes` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `mensajes` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `institucion_id` bigint NOT NULL,
  `conversacion_id` bigint NOT NULL,
  `autor_id` bigint DEFAULT NULL,
  `tipo` varchar(25) COLLATE utf8mb4_unicode_ci NOT NULL,
  `texto` text COLLATE utf8mb4_unicode_ci,
  `tipo_documento` varchar(30) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `documento_id` bigint DEFAULT NULL,
  `editado_en` datetime(6) DEFAULT NULL,
  `eliminado_en` datetime(6) DEFAULT NULL,
  `creado_en` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_mensajes_conversacion` (`conversacion_id`, `id`),
  CONSTRAINT `fk_mensajes_conversacion` FOREIGN KEY (`conversacion_id`) REFERENCES `conversaciones` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_mensajes_autor` FOREIGN KEY (`autor_id`) REFERENCES `usuarios` (`id`),
  CONSTRAINT `fk_mensajes_documento` FOREIGN KEY (`documento_id`) REFERENCES `documentos` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Hasta qué mensaje leyó cada participante (no leídos y "visto") y hasta cuál se le avisó por correo
CREATE TABLE `conversacion_lecturas` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `institucion_id` bigint NOT NULL,
  `conversacion_id` bigint NOT NULL,
  `usuario_id` bigint NOT NULL,
  `ultimo_leido_id` bigint NOT NULL DEFAULT 0,
  `correo_hasta_id` bigint NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_lectura` (`conversacion_id`, `usuario_id`),
  CONSTRAINT `fk_lecturas_conversacion` FOREIGN KEY (`conversacion_id`) REFERENCES `conversaciones` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_lecturas_usuario` FOREIGN KEY (`usuario_id`) REFERENCES `usuarios` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `adjuntos` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `institucion_id` bigint NOT NULL,
  `aviso_id` bigint DEFAULT NULL,
  `mensaje_id` bigint DEFAULT NULL,
  `subido_por` bigint NOT NULL,
  `nombre` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `public_id` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `formato` varchar(10) COLLATE utf8mb4_unicode_ci NOT NULL,
  `tamano_bytes` bigint NOT NULL,
  `creado_en` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_adjuntos_aviso` (`aviso_id`),
  KEY `idx_adjuntos_mensaje` (`mensaje_id`),
  CONSTRAINT `fk_adjuntos_aviso` FOREIGN KEY (`aviso_id`) REFERENCES `avisos` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_adjuntos_mensaje` FOREIGN KEY (`mensaje_id`) REFERENCES `mensajes` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_adjuntos_usuario` FOREIGN KEY (`subido_por`) REFERENCES `usuarios` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

ALTER TABLE `notificaciones`
  ADD COLUMN `enlace` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL;
