-- src/main/resources/db/migration/V4__codigo_verificacion.sql
CREATE TABLE codigos_verificacion (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    email      VARCHAR(255) NOT NULL,
    codigo     VARCHAR(6)   NOT NULL,
    tipo       VARCHAR(50)  NOT NULL DEFAULT 'CAMBIO_PASSWORD',
    usado      BOOLEAN      NOT NULL DEFAULT FALSE,
    expira_en  DATETIME     NOT NULL,
    creado_en  DATETIME     NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE INDEX idx_codigos_email_tipo ON codigos_verificacion(email, tipo, usado);