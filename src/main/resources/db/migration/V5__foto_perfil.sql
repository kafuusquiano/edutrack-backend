-- src/main/resources/db/migration/V5__foto_perfil.sql
ALTER TABLE usuarios
  ADD COLUMN foto_perfil VARCHAR(500) NULL AFTER sector;