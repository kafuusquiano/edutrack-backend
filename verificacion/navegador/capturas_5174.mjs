// Capturas de las pantallas clave en escritorio (1366 px) y móvil (375 px), para comparar antes y después de un
// cambio visual. Usa las sesiones del último recorrido (sesiones.json, tokens de menos de 24 h) y el frontend en 5173.
// Uso: node capturas.mjs <carpeta_salida>
import fs from 'node:fs'
import path from 'node:path'
import puppeteer from 'puppeteer-core'

const salida = process.argv[2]
if (!salida) { console.error('Uso: node capturas.mjs <carpeta_salida>'); process.exit(1) }
fs.mkdirSync(salida, { recursive: true })

const sesiones = JSON.parse(fs.readFileSync(new URL('./sesiones.json', import.meta.url), 'utf8'))
const ORIGEN = 'http://localhost:5174'
const CHROME = process.env.CHROME_PATH || 'C:/Program Files/Google/Chrome/Application/chrome.exe'

const PANTALLAS = {
  publico: ['/login', '/register', '/recuperar-password'],
  ESTUDIANTE: ['/estudiante/dashboard', '/estudiante/horas', '/estudiante/solicitudes', '/estudiante/mensajes'],
  COORDINADOR: ['/coordinador/dashboard', '/coordinador/solicitudes', '/coordinador/seguimiento', '/coordinador/revision'],
  EMPRESA: ['/empresa/dashboard', '/empresa/practicantes'],
}
const ANCHOS = { escritorio: { width: 1366, height: 900 }, movil: { width: 412, height: 900, isMobile: true, hasTouch: true, deviceScaleFactor: 2 } }
// Sin animaciones ni transiciones: dos corridas sin cambios dan la misma imagen
const QUIETO = '*,*::before,*::after{animation:none!important;transition:none!important;caret-color:transparent!important}'

const nombreArchivo = (rol, ruta, ancho) => `${rol}${ruta === '/' ? '_inicio' : ruta.replaceAll('/', '_')}.${ancho}.png`

const navegador = await puppeteer.launch({ executablePath: CHROME, headless: true, args: ['--no-sandbox'] })
const avisos = []
try {
  for (const [rol, rutas] of Object.entries(PANTALLAS)) {
    const s = sesiones[rol]
    if (rol !== 'publico' && !s?.token) { avisos.push(`${rol}: sin sesión en sesiones.json (corre recorrido.sh)`); continue }
    for (const [nombreAncho, vista] of Object.entries(ANCHOS)) {
      const contexto = await navegador.createBrowserContext()
      try {
        const pagina = await contexto.newPage()
        await pagina.setViewport(vista)
        await pagina.emulateMediaFeatures([{ name: 'prefers-reduced-motion', value: 'reduce' }])
        if (s?.token) {
          await pagina.goto(ORIGEN + '/login', { waitUntil: 'domcontentloaded' })
          await pagina.evaluate((token, user) => {
            localStorage.setItem('token', token)
            localStorage.setItem('user', JSON.stringify(user))
          }, s.token, s.user)
        }
        for (const ruta of rutas) {
          try {
            await pagina.goto(ORIGEN + ruta, { waitUntil: 'domcontentloaded', timeout: 20000 })
            try { await pagina.waitForNetworkIdle({ idleTime: 500, concurrency: 1, timeout: 6000 }) } catch { /* sondeos */ }
            await pagina.addStyleTag({ content: QUIETO })
            await pagina.evaluate(() => Promise.race([document.fonts.ready, new Promise(r => setTimeout(r, 3000))]))
            // Una sesión caducada lleva al login: capturarlo con el nombre de otra pantalla falsearía la comparación
            const final = new URL(pagina.url()).pathname
            if (final !== ruta) { avisos.push(`${nombreAncho} ${ruta}: terminó en ${final} (¿sesión caducada?)`); continue }
            // La app recorta el desborde (overflow-x hidden/clip): se mide qué elementos salen de la pantalla
            // Se ignora lo que está dentro de un contenedor desplazable (pestañas), recortado a propósito (cabecera
            // de tabla oculta en móvil), oculto, o dentro de un iframe de terceros
            const fuera = await pagina.evaluate(() => {
              const contenido = (el) => {
                for (let a = el.parentElement; a && a !== document.body; a = a.parentElement) {
                  const s = getComputedStyle(a)
                  if (['auto', 'scroll'].includes(s.overflowX) || s.clipPath !== 'none' || s.visibility === 'hidden' || s.display === 'none') return true
                  if (s.position === 'fixed' && a.getBoundingClientRect().right <= 0) return true
                }
                return false
              }
              return [...document.querySelectorAll('body *')]
                .filter(el => { const r = el.getBoundingClientRect(); const s = getComputedStyle(el)
                  return r.width > 0 && r.right > window.innerWidth + 1 && s.position !== 'fixed' && s.visibility !== 'hidden' && !contenido(el) })
                .slice(0, 3).map(el => `${el.tagName.toLowerCase()}.${[...el.classList].join('.')}`)
            })
            if (fuera.length) avisos.push(`${nombreAncho} ${ruta}: se sale de la pantalla ${fuera.join(', ')}`)
            const archivo = nombreArchivo(rol, ruta, nombreAncho)
            await pagina.screenshot({ path: path.join(salida, archivo), fullPage: true })
            console.log('captura', archivo)
          } catch (e) {
            avisos.push(`${nombreAncho} ${ruta}: ${e.message.split('\n')[0]}`)
          }
        }
      } finally {
        await contexto.close()
      }
    }
  }
} finally {
  await navegador.close()
}
console.log(avisos.length ? 'AVISOS:\n' + avisos.join('\n') : 'Sin desborde ni avisos')
