-- CV de los estudiantes: archivo privado en Cloudinary (un CV por estudiante).
-- visible_empresas: el estudiante decide si las empresas de su institución lo encuentran en "Talento".
-- consentimiento_en: cuándo dio ese consentimiento (Ley 29733).

CREATE TABLE `curriculums` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `usuario_id` bigint NOT NULL,
  `institucion_id` bigint NOT NULL,
  `public_id` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `formato` varchar(10) COLLATE utf8mb4_unicode_ci NOT NULL,
  `nombre_archivo` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `tamano_bytes` bigint NOT NULL,
  `visible_empresas` bit(1) NOT NULL DEFAULT b'0',
  `consentimiento_en` datetime(6) DEFAULT NULL,
  `subido_en` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_curriculums_usuario` (`usuario_id`),
  CONSTRAINT `fk_curriculums_usuario` FOREIGN KEY (`usuario_id`) REFERENCES `usuarios` (`id`),
  CONSTRAINT `fk_curriculums_institucion` FOREIGN KEY (`institucion_id`) REFERENCES `instituciones` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
