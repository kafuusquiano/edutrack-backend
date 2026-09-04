-- V7__2fa_and_email_verification.sql
-- Agrega soporte para verificación de email, 2FA y proveedor de login

ALTER TABLE usuarios
    ADD COLUMN email_verificado  BOOLEAN      NOT NULL DEFAULT FALSE,
    ADD COLUMN dos_factores      BOOLEAN      NOT NULL DEFAULT FALSE,
    ADD COLUMN proveedor         VARCHAR(20)  NOT NULL DEFAULT 'LOCAL';

-- Los usuarios existentes quedan verificados para no romper el sistema
UPDATE usuarios SET email_verificado = TRUE WHERE proveedor = 'LOCAL';