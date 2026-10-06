-- Ofertas de prácticas y encuesta de satisfacción:
--  · ofertas_practica: vacantes que publica una empresa con convenio vigente; los estudiantes postulan desde ellas
--  · solicitudes.oferta_id: la postulación viene de una oferta (opcional)
--  · evaluaciones.recomendaria: "¿la recomendarías?" de 0 a 10 (para el NPS por empresa)

CREATE TABLE `ofertas_practica` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `institucion_id` bigint NOT NULL,
  `empresa_id` bigint NOT NULL,
  `convenio_id` bigint NOT NULL,
  `titulo` varchar(150) COLLATE utf8mb4_unicode_ci NOT NULL,
  `descripcion` text COLLATE utf8mb4_unicode_ci NOT NULL,
  `requisitos` text COLLATE utf8mb4_unicode_ci,
  `area` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `modalidad` varchar(15) COLLATE utf8mb4_unicode_ci NOT NULL,
  `vacantes` int NOT NULL,
  `carreras` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `fecha_inicio` date NOT NULL,
  `fecha_fin` date NOT NULL,
  `cierre_postulacion` date NOT NULL,
  `estado` varchar(15) COLLATE utf8mb4_unicode_ci NOT NULL,
  `creado_por` bigint NOT NULL,
  `creado_en` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_ofertas_estado` (`estado`, `cierre_postulacion`),
  CONSTRAINT `fk_ofertas_empresa` FOREIGN KEY (`empresa_id`) REFERENCES `empresas` (`id`),
  CONSTRAINT `fk_ofertas_convenio` FOREIGN KEY (`convenio_id`) REFERENCES `convenios` (`id`),
  CONSTRAINT `fk_ofertas_creado_por` FOREIGN KEY (`creado_por`) REFERENCES `usuarios` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

ALTER TABLE `solicitudes`
  ADD COLUMN `oferta_id` bigint DEFAULT NULL,
  ADD CONSTRAINT `fk_solicitudes_oferta` FOREIGN KEY (`oferta_id`) REFERENCES `ofertas_practica` (`id`);

ALTER TABLE `evaluaciones`
  ADD COLUMN `recomendaria` int DEFAULT NULL;
