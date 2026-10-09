// Capturas de las pantallas clave en escritorio (1366 px) y móvil (375 px), para comparar antes y después de un
// cambio visual. Usa las sesiones del último recorrido (sesiones.json) y el frontend servido en 5173.
// Uso: node capturas.mjs <carpeta_salida>
import fs from 'node:fs'
import path from 'node:path'
import puppeteer from 'puppeteer-core'

const salida = process.argv[2]
if (!salida) { console.error('Uso: node capturas.mjs <carpeta_salida>'); process.exit(1) }
fs.mkdirSync(salida, { recursive: true })

const sesiones = JSON.parse(fs.readFileSync(new URL('./sesiones.json', import.meta.url), 'utf8'))
const ORIGEN = 'http://localhost:5173'
const CHROME = process.env.CHROME_PATH || 'C:/Program Files/Google/Chrome/Application/chrome.exe'

const PANTALLAS = {
  publico: ['/', '/login'],
  ESTUDIANTE: ['/estudiante/dashboard', '/estudiante/horas', '/estudiante/solicitudes', '/estudiante/mensajes'],
  COORDINADOR: ['/coordinador/dashboard', '/coordinador/solicitudes', '/coordinador/seguimiento', '/coordinador/revision'],
  EMPRESA: ['/empresa/dashboard', '/empresa/practicantes'],
}
const ANCHOS = { escritorio: { width: 1366, height: 900 }, movil: { width: 375, height: 812, isMobile: true, hasTouch: true, deviceScaleFactor: 2 } }

const navegador = await puppeteer.launch({ executablePath: CHROME, headless: true, args: ['--no-sandbox'] })
const desbordes = []
for (const [rol, rutas] of Object.entries(PANTALLAS)) {
  const s = sesiones[rol]
  for (const [nombreAncho, vista] of Object.entries(ANCHOS)) {
    const contexto = await navegador.createBrowserContext()
    const pagina = await contexto.newPage()
    await pagina.setViewport(vista)
    if (s?.token) {
      await pagina.goto(ORIGEN + '/login', { waitUntil: 'domcontentloaded' })
      await pagina.evaluate((token, user) => {
        localStorage.setItem('token', token)
        localStorage.setItem('user', JSON.stringify(user))
      }, s.token, s.user)
    }
    for (const ruta of rutas) {
      await pagina.goto(ORIGEN + ruta, { waitUntil: 'domcontentloaded', timeout: 20000 })
      try { await pagina.waitForNetworkIdle({ idleTime: 500, concurrency: 1, timeout: 6000 }) } catch { /* sondeos */ }
      await new Promise(r => setTimeout(r, 600))
      const ancho = await pagina.evaluate(() => document.documentElement.scrollWidth - window.innerWidth)
      if (ancho > 1) desbordes.push(`${nombreAncho} ${ruta}: ${ancho}px de desborde horizontal`)
      const archivo = `${rol}${ruta.replace(/\//g, '_') || '_inicio'}.${nombreAncho}.png`.replace('__', '_')
      await pagina.screenshot({ path: path.join(salida, archivo), fullPage: true })
      console.log('captura', archivo)
    }
    await contexto.close()
  }
}
await navegador.close()
console.log(desbordes.length ? 'DESBORDES:\n' + desbordes.join('\n') : 'Sin desborde horizontal')
