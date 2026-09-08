CREATE TABLE asistente_config (
    id                      BIGINT AUTO_INCREMENT PRIMARY KEY,
    usuario_id              BIGINT NOT NULL UNIQUE,
    puede_ver_solicitudes   BOOLEAN NOT NULL DEFAULT TRUE,
    puede_ver_horas         BOOLEAN NOT NULL DEFAULT TRUE,
    puede_ver_documentos    BOOLEAN NOT NULL DEFAULT TRUE,
    puede_ver_usuarios      BOOLEAN NOT NULL DEFAULT FALSE,
    puede_crear_registros   BOOLEAN NOT NULL DEFAULT FALSE,
    puede_cambiar_estados   BOOLEAN NOT NULL DEFAULT FALSE,
    puede_eliminar          BOOLEAN NOT NULL DEFAULT FALSE,
    FOREIGN KEY (usuario_id) REFERENCES usuarios(id)
);