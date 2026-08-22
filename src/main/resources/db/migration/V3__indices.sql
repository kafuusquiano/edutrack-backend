-- Índices para optimización de consultas frecuentes
CREATE INDEX idx_solicitudes_estudiante ON solicitudes(estudiante_id);
CREATE INDEX idx_solicitudes_empresa    ON solicitudes(empresa_id);
CREATE INDEX idx_solicitudes_estado     ON solicitudes(estado);
CREATE INDEX idx_convenios_empresa      ON convenios(empresa_id);
CREATE INDEX idx_convenios_estado       ON convenios(estado);
CREATE INDEX idx_registro_horas_sol     ON registro_horas(solicitud_id);
CREATE INDEX idx_documentos_solicitud   ON documentos(solicitud_id);
CREATE INDEX idx_evaluaciones_solicitud ON evaluaciones(solicitud_id);
CREATE INDEX idx_notificaciones_usuario ON notificaciones(usuario_id);