#!/usr/bin/env bash
# ════════════════════════════════════════════════════════════════════
#  Chequeo de salud de EduTrack en producción (API + web)
#
#  Uso:   ./scripts/verificar_salud.sh
#  Opcional:
#    API_URL    por defecto https://edutrack-backend-4iqu.onrender.com
#    WEB_URL    por defecto https://edutrack-ten-xi.vercel.app
#    UMBRAL_MS  tiempo de respuesta que se considera lento (por defecto 2000 ms; SLA del cap. 3.3)
#
#  Escribe una línea por comprobación con nivel INFO / WARN / ERROR y sale con 1 si algo está caído.
#  Lo usa el workflow salud-produccion.yml cada hora (GitHub avisa por correo si falla).
# ════════════════════════════════════════════════════════════════════
set -uo pipefail

API_URL="${API_URL:-https://edutrack-backend-4iqu.onrender.com}"
WEB_URL="${WEB_URL:-https://edutrack-ten-xi.vercel.app}"
UMBRAL_MS="${UMBRAL_MS:-2000}"
fallos=0

log() { echo "$(date -u +%Y-%m-%dT%H:%M:%SZ) [$1] salud: $2"; }

# Render gratis duerme el servicio sin tráfico: el primer intento puede tardar ~1 min en despertarlo
comprobar() {
  local nombre="$1" url="$2" esperado="$3"
  local salida codigo segundos ms cuerpo
  salida=$(curl -s -o /tmp/salud_cuerpo -w "%{http_code} %{time_total}" --max-time 90 --retry 2 --retry-delay 5 "$url")
  codigo="${salida%% *}"
  segundos="${salida##* }"
  ms=$(awk -v s="$segundos" 'BEGIN { printf "%d", s * 1000 }')
  cuerpo=$(head -c 200 /tmp/salud_cuerpo 2>/dev/null || true)

  if [ "$codigo" != "200" ] || { [ -n "$esperado" ] && ! grep -q "$esperado" <<< "$cuerpo"; }; then
    log ERROR "$nombre caído: HTTP $codigo en $ms ms ($url) $cuerpo"
    fallos=$((fallos + 1))
  elif [ "$ms" -gt "$UMBRAL_MS" ]; then
    log WARN "$nombre lento: HTTP $codigo en $ms ms (umbral $UMBRAL_MS ms)"
  else
    log INFO "$nombre OK: HTTP $codigo en $ms ms"
  fi
  if [ -n "${GITHUB_STEP_SUMMARY:-}" ]; then
    echo "| $nombre | $codigo | $ms ms |" >> "$GITHUB_STEP_SUMMARY"
  fi
}

if [ -n "${GITHUB_STEP_SUMMARY:-}" ]; then
  printf "### Salud de producción\n\n| Servicio | HTTP | Tiempo |\n|---|---|---|\n" >> "$GITHUB_STEP_SUMMARY"
fi

comprobar "API (health)" "$API_URL/actuator/health" '"status":"UP"'
comprobar "API (info)"   "$API_URL/actuator/info"   'EduTrack'
comprobar "Web"          "$WEB_URL/"                ''

if [ "$fallos" -gt 0 ]; then
  log ERROR "$fallos comprobación(es) fallaron"
  exit 1
fi
log INFO "todo en orden"
