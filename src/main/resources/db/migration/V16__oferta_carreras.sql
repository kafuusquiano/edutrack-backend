-- Primera forma normal: las carreras destino de cada oferta dejan de ser un texto separado por "|"
-- (ofertas_practica.carreras) y pasan a una tabla propia, una fila por carrera. Sin filas = todas las carreras.
CREATE TABLE `oferta_carreras` (
  `oferta_id` bigint NOT NULL,
  `carrera` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`oferta_id`, `carrera`),
  CONSTRAINT `fk_oferta_carreras_oferta` FOREIGN KEY (`oferta_id`) REFERENCES `ofertas_practica` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Copia los datos existentes partiendo el texto en cada "|"
INSERT INTO `oferta_carreras` (`oferta_id`, `carrera`)
WITH RECURSIVE partes (oferta_id, carrera, resto) AS (
  SELECT id,
         SUBSTRING_INDEX(carreras, '|', 1),
         IF(LOCATE('|', carreras) > 0, SUBSTRING(carreras, LOCATE('|', carreras) + 1), NULL)
  FROM ofertas_practica
  WHERE carreras IS NOT NULL AND carreras <> ''
  UNION ALL
  SELECT oferta_id,
         SUBSTRING_INDEX(resto, '|', 1),
         IF(LOCATE('|', resto) > 0, SUBSTRING(resto, LOCATE('|', resto) + 1), NULL)
  FROM partes
  WHERE resto IS NOT NULL
)
SELECT DISTINCT oferta_id, LEFT(TRIM(carrera), 100) FROM partes WHERE TRIM(carrera) <> '';

ALTER TABLE `ofertas_practica` DROP COLUMN `carreras`;
