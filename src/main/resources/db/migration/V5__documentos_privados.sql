-- Documentos privados: los nuevos se guardan en Cloudinary sin URL pública y se sirven desde el backend.
-- Los anteriores (públicos) se conservan y se marcan con su tipo de recurso real para poder borrarlos.

ALTER TABLE `documentos`
  MODIFY `url` varchar(255) COLLATE utf8mb4_unicode_ci NULL,
  ADD COLUMN `formato` varchar(10) COLLATE utf8mb4_unicode_ci NULL,
  ADD COLUMN `recurso_tipo` varchar(10) COLLATE utf8mb4_unicode_ci NULL,
  ADD COLUMN `privado` bit(1) NOT NULL DEFAULT b'0';

-- Documentos antiguos: el tipo de recurso está en la URL (.../image/upload/... o .../raw/upload/...)
UPDATE `documentos`
  SET `recurso_tipo` = CASE WHEN `url` LIKE '%/raw/upload/%' THEN 'raw' ELSE 'image' END,
      `formato`      = LOWER(SUBSTRING_INDEX(`url`, '.', -1))
  WHERE `url` IS NOT NULL;
