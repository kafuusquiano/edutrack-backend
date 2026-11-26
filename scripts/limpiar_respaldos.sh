#!/usr/bin/env bash
# ════════════════════════════════════════════════════════════════════
#  Rotación de respaldos locales: conserva los N más recientes y borra el resto
#
#  Uso:   ./scripts/limpiar_respaldos.sh            (carpeta ./respaldos, conserva 7)
#         BACKUP_DIR=D:/respaldos CONSERVAR=14 ./scripts/limpiar_respaldos.sh
#
#  En GitHub Actions no hace falta: los artefactos caducan solos a los 30 días (retention-days).
# ════════════════════════════════════════════════════════════════════
set -euo pipefail

BACKUP_DIR="${BACKUP_DIR:-./respaldos}"
CONSERVAR="${CONSERVAR:-7}"

log() { echo "$(date -u +%Y-%m-%dT%H:%M:%SZ) [$1] limpieza: $2"; }

[ -d "$BACKUP_DIR" ] || { log WARN "no existe $BACKUP_DIR, nada que limpiar"; exit 0; }

# Respaldos ordenados del más nuevo al más viejo (el nombre lleva la fecha, así que el orden alfabético sirve)
mapfile -t respaldos < <(ls -1 "$BACKUP_DIR" | grep -E '^respaldo_bd_.*\.sql\.gz(\.gpg)?$' | sort -r)
total=${#respaldos[@]}

if [ "$total" -le "$CONSERVAR" ]; then
  log INFO "$total respaldo(s), límite $CONSERVAR: no se borra nada"
  exit 0
fi

for viejo in "${respaldos[@]:$CONSERVAR}"; do
  rm -f "$BACKUP_DIR/$viejo" "$BACKUP_DIR/$viejo.sha256"
  log INFO "borrado $viejo"
done
log INFO "quedan $CONSERVAR de $total respaldos"
