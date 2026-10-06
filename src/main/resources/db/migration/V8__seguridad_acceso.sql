-- Seguridad de acceso:
--  · codigos_verificacion.intentos: fallos acumulados; al llegar al máximo el código se invalida (anti fuerza bruta)
--  · usuarios.password_cambiado_en: los tokens emitidos antes de esta fecha dejan de ser válidos

ALTER TABLE `codigos_verificacion`
  ADD COLUMN `intentos` int NOT NULL DEFAULT 0;

ALTER TABLE `usuarios`
  ADD COLUMN `password_cambiado_en` datetime(6) DEFAULT NULL;
