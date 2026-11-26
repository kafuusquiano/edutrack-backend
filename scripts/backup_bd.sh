#!/usr/bin/env bash
# ════════════════════════════════════════════════════════════════════
#  Respaldo lógico de la base de datos de EduTrack (mysqldump + gzip [+ cifrado GPG])
#
#  Uso:   DB_HOST=... DB_PORT=... DB_NAME=... DB_USER=... DB_PASSWORD=... ./scripts/backup_bd.sh
#  Opcional:
#    BACKUP_DIR         carpeta de salida (por defecto ./respaldos)
#    BACKUP_PASSPHRASE  si se define, el archivo se cifra con GPG (AES-256) y se borra la copia sin cifrar
#    DB_SSL             REQUIRED (por defecto, Aiven lo exige) o DISABLED para un MySQL local
#
#  Lo usa el workflow .github/workflows/respaldo-bd.yml todos los días; también sirve a mano.
#  Sale con código distinto de 0 si algo falla, para que el cron lo marque como fallido.
# ════════════════════════════════════════════════════════════════════
set -euo pipefail

: "${DB_HOST:?Falta DB_HOST}"
: "${DB_PORT:?Falta DB_PORT}"
: "${DB_NAME:?Falta DB_NAME}"
: "${DB_USER:?Falta DB_USER}"
: "${DB_PASSWORD:?Falta DB_PASSWORD}"
BACKUP_DIR="${BACKUP_DIR:-./respaldos}"
DB_SSL="${DB_SSL:-REQUIRED}"

log() { echo "$(date -u +%Y-%m-%dT%H:%M:%SZ) [$1] respaldo: $2"; }

mkdir -p "$BACKUP_DIR"
marca="$(date -u +%Y%m%d_%H%M%S)"
# El nombre no lleva DB_NAME: en GitHub Actions es un secreto y GitHub ocultaría cualquier texto que lo contenga
archivo="$BACKUP_DIR/respaldo_bd_${marca}.sql.gz"

log INFO "inicio ${DB_NAME}@${DB_HOST}:${DB_PORT}"
inicio=$(date +%s)

# La contraseña va por MYSQL_PWD y no en la línea de comandos (no queda visible en la lista de procesos)
# --single-transaction: copia consistente sin bloquear las tablas InnoDB mientras la app sigue funcionando
# --set-gtid-purged=OFF: Aiven usa GTID; sin esto el respaldo no se puede restaurar en otro servidor
MYSQL_PWD="$DB_PASSWORD" mysqldump \
  --host="$DB_HOST" --port="$DB_PORT" --user="$DB_USER" \
  --ssl-mode="$DB_SSL" \
  --single-transaction --quick --routines --triggers --events \
  --set-gtid-purged=OFF --no-tablespaces \
  --default-character-set=utf8mb4 \
  "$DB_NAME" | gzip -9 > "$archivo"

# mysqldump termina el archivo con «-- Dump completed»: si no está, la copia quedó cortada
if ! gzip -cd "$archivo" | tail -n 1 | grep -q "Dump completed"; then
  log ERROR "el respaldo está incompleto: $archivo"
  exit 1
fi

tablas=$(gzip -cd "$archivo" | grep -c "^CREATE TABLE" || true)
if [ "${BACKUP_PASSPHRASE:-}" != "" ]; then
  gpg --batch --yes --quiet --pinentry-mode loopback --passphrase "$BACKUP_PASSPHRASE" \
      --symmetric --cipher-algo AES256 -o "$archivo.gpg" "$archivo"
  rm -f "$archivo"
  archivo="$archivo.gpg"
fi
# Solo el nombre (sin carpeta): restaurar_bd.sh lo comprueba desde la carpeta del respaldo
(cd "$(dirname "$archivo")" && sha256sum "$(basename "$archivo")" > "$(basename "$archivo").sha256")

tamano=$(du -h "$archivo" | cut -f1)
log INFO "fin: $archivo ($tamano, $tablas tablas, $(( $(date +%s) - inicio )) s)"

# En GitHub Actions deja la ruta para los pasos siguientes
if [ -n "${GITHUB_OUTPUT:-}" ]; then
  echo "archivo=$archivo" >> "$GITHUB_OUTPUT"
  echo "tablas=$tablas" >> "$GITHUB_OUTPUT"
  echo "tamano=$tamano" >> "$GITHUB_OUTPUT"
fi
