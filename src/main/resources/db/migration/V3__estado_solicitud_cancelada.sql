-- Estado CANCELADA: cierre anticipado de una práctica por el coordinador.
-- Distinto de FINALIZADA, que solo se alcanza con las horas requeridas cumplidas.
ALTER TABLE `solicitudes`
  MODIFY `estado` enum('APROBADA','CANCELADA','EN_CURSO','FINALIZADA','PENDIENTE','RECHAZADA')
  COLLATE utf8mb4_unicode_ci NOT NULL;
