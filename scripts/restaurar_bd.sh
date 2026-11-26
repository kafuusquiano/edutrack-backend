#!/usr/bin/env bash
# ════════════════════════════════════════════════════════════════════
#  Restaura un respaldo hecho por backup_bd.sh (.sql.gz o .sql.gz.gpg)
#
#  Uso:   CONFIRMAR=si DB_HOST=... DB_PORT=... DB_NAME=... DB_USER=... DB_PASSWORD=... \
#           ./scripts/restaurar_bd.sh respaldos/edutrack_edutrack_20261126_080000.sql.gz.gpg
#  Opcional:
#    BACKUP_PASSPHRASE  necesaria si el archivo está cifrado (.gpg)
#    DB_SSL             REQUIRED o DISABLED (por defecto DISABLED: lo normal es restaurar en un MySQL de prueba)
#
#  CUIDADO: reemplaza las tablas de DB_NAME por las del respaldo. Por eso exige CONFIRMAR=si.
#  Lo usa el workflow respaldo-bd.yml para probar cada respaldo en un MySQL desechable.
# ════════════════════════════════════════════════════════════════════
set -euo pipefail

archivo="${1:?Indica el archivo de respaldo}"
: "${DB_HOST:?Falta DB_HOST}"
: "${DB_PORT:?Falta DB_PORT}"
: "${DB_NAME:?Falta DB_NAME}"
: "${DB_USER:?Falta DB_USER}"
: "${DB_PASSWORD:?Falta DB_PASSWORD}"
DB_SSL="${DB_SSL:-DISABLED}"

log() { echo "$(date -u +%Y-%m-%dT%H:%M:%SZ) [$1] restauracion: $2"; }

if [ "${CONFIRMAR:-}" != "si" ]; then
  log ERROR "esto reemplaza los datos de ${DB_NAME}@${DB_HOST}. Repite con CONFIRMAR=si"
  exit 2
fi

# Si existe el .sha256 que generó backup_bd.sh, se comprueba que el archivo no cambió
if [ -f "$archivo.sha256" ]; then
  (cd "$(dirname "$archivo")" && sha256sum -c --quiet "$(basename "$archivo").sha256")
  log INFO "suma SHA-256 correcta"
fi

leer() {
  if [[ "$archivo" == *.gpg ]]; then
    : "${BACKUP_PASSPHRASE:?El respaldo está cifrado: falta BACKUP_PASSPHRASE}"
    gpg --batch --quiet --pinentry-mode loopback --passphrase "$BACKUP_PASSPHRASE" -d "$archivo" | gzip -cd
  else
    gzip -cd "$archivo"
  fi
}

mysql_cmd() {
  MYSQL_PWD="$DB_PASSWORD" mysql --host="$DB_HOST" --port="$DB_PORT" --user="$DB_USER" \
    --ssl-mode="$DB_SSL" --default-character-set=utf8mb4 "$@"
}

log INFO "inicio: $archivo -> ${DB_NAME}@${DB_HOST}:${DB_PORT}"
inicio=$(date +%s)
mysql_cmd -e "CREATE DATABASE IF NOT EXISTS \`$DB_NAME\` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci"
leer | mysql_cmd "$DB_NAME"

# Comprobación: cuántas tablas quedaron y en qué versión de Flyway está el esquema
tablas=$(mysql_cmd -N -e "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='$DB_NAME'")
version=$(mysql_cmd -N -e "SELECT MAX(CAST(version AS UNSIGNED)) FROM \`$DB_NAME\`.flyway_schema_history WHERE success=1" 2>/dev/null || echo "?")
usuarios=$(mysql_cmd -N -e "SELECT COUNT(*) FROM \`$DB_NAME\`.usuarios" 2>/dev/null || echo "?")
log INFO "fin en $(( $(date +%s) - inicio )) s: $tablas tablas, esquema V$version, $usuarios usuarios"

if [ -n "${GITHUB_OUTPUT:-}" ]; then
  { echo "tablas=$tablas"; echo "version=$version"; echo "usuarios=$usuarios"; } >> "$GITHUB_OUTPUT"
fi
[ "$tablas" -gt 0 ] || { log ERROR "la base quedó vacía"; exit 1; }
