-- Panel de plataforma y derechos ARCO:
--  · rol PLATAFORMA: el dueño del servicio administra instituciones (alta, suspensión, primer administrador)
--  · institución interna de la plataforma: aloja esas cuentas y no admite registros
--  · usuarios.eliminado_en: la cuenta se eliminó a pedido del titular (sus datos personales se anonimizaron)

ALTER TABLE `usuarios`
  MODIFY `rol` enum('ADMIN_INSTITUCION','COORDINADOR','EMPRESA','ESTUDIANTE','PLATAFORMA','SUPERVISOR_EMPRESA')
  COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  ADD COLUMN `eliminado_en` datetime(6) DEFAULT NULL;

ALTER TABLE `instituciones`
  ADD COLUMN `es_plataforma` bit(1) NOT NULL DEFAULT b'0',
  ADD COLUMN `contacto_email` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL;

INSERT INTO `instituciones` (`nombre`, `codigo`, `horas_requeridas`, `activa`, `es_plataforma`, `creado_en`)
VALUES ('EduTrack · Plataforma', 'EDUTRACK-PLATAFORMA', 0, b'1', b'1', NOW(6));
