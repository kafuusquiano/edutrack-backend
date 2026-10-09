#!/bin/bash
# Recorrido en Chrome real de todas las pantallas de los 6 roles (ver README.md).
# Uso: bash recorrido.sh <salida.json>        (requiere el backend de pruebas en 8081)
AQUI="$(cd "$(dirname "$0")" && pwd)"
FRONT="${FRONTEND_DIR:-$AQUI/../../../edutrack-frontend-}"
SALIDA="$(cd "$(dirname "$1")" && pwd)/$(basename "$1")"
detener_5173() { for pid in $(netstat -ano | grep ":5173 " | grep LISTENING | awk '{print $5}' | sort -u); do taskkill //F //PID "$pid" > /dev/null 2>&1; done; }

cd "$FRONT" || { echo "No encuentro el frontend en $FRONT (define FRONTEND_DIR)"; exit 1; }
detener_5173
VITE_API_URL=http://localhost:8081/api npx vite build --outDir "$AQUI/dist" --emptyOutDir > "$AQUI/build.log" 2>&1 || { echo "BUILD FALLÓ"; tail -20 "$AQUI/build.log"; exit 1; }
nohup npx vite preview --outDir "$AQUI/dist" --port 5173 --strictPort > "$AQUI/preview.log" 2>&1 &
for i in $(seq 1 30); do curl -s -o /dev/null http://localhost:5173/ && break; sleep 1; done
PYTHONIOENCODING=utf-8 python "$AQUI/recorrido.py" "$SALIDA"
detener_5173
