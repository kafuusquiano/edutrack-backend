# Recorrido en navegador real

Abre EduTrack en Chrome (sin ventana) con los 6 roles y visita **todas las pantallas del menú**, perfil y
configuración de cada uno, más las páginas públicas (76 en total). De cada pantalla guarda una huella: URL final,
títulos, menú y cantidad de botones, enlaces y campos, y los errores de JavaScript o respuestas 5xx de la API.

Sirve para comprobar que un cambio interno (refactor, reorganización) **no cambia lo que ve el usuario**.

## Requisitos

- Backend de pruebas en `8081` con el correo desactivado (igual que las suites de `verificacion/`).
- Google Chrome instalado (`CHROME_PATH` si no está en la ruta por defecto de Windows).
- El repositorio del frontend junto a este (`../edutrack-frontend-`) o en `FRONTEND_DIR`.
- `MYSQL_BIN` como en las suites (el recorrido crea un supervisor temporal y **restaura la BD al terminar**).
- Una vez: `npm install` en esta carpeta (solo `puppeteer-core`; usa el Chrome instalado).

## Uso

```bash
# Línea base antes del cambio
bash recorrido.sh base.json
# ...cambio...
bash recorrido.sh despues.json
python comparar.py base.json despues.json
```

`comparar.py` muestra las pantallas que difieren. Los carruseles del panel de estudiante y empresa rotan cada
5 segundos: una diferencia solo en su título no es un cambio real.

Pruebas puntuales (con `sesiones.json` del último recorrido y el frontend servido en 5173):

- `node prueba_especial.mjs limite` — con una pantalla rota a propósito en un build de prueba: el límite de error
  muestra su aviso y el resto sigue funcionando.
- `node prueba_especial.mjs modulos` — con el backend arrancado con `--app.modulos.ofertas=false
  --app.modulos.asistente=false`: desaparecen del menú, su ruta lleva al inicio y no hay EduBot flotante.

Capturas para comparar un cambio visual (con el frontend servido en 5173):

- `node capturas.mjs <carpeta>` — 12 pantallas clave en 1366 y 375 px, sin animaciones. Avisa si una pantalla
  terminó en otra URL (sesión caducada: los tokens de `sesiones.json` duran 24 h; vuelve a correr `recorrido.sh`)
  y si algún elemento se sale de la pantalla (la app recorta el desborde, así que se mide elemento por elemento).

`sesiones.json` contiene tokens de prueba: está en `.gitignore`.
