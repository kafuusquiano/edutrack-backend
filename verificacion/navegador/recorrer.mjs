// Recorre cada pantalla de cada rol en Chrome real y guarda una "huella" de lo que se ve.
// Uso: node recorrer.mjs <sesiones.json> <salida.json>
// sesiones.json: { "<rol>": { token, user, rutas: [...] }, "publico": { rutas: [...] } }
import puppeteer from 'puppeteer-core'
import fs from 'node:fs'

const [,, archivoSesiones, archivoSalida] = process.argv
const sesiones = JSON.parse(fs.readFileSync(archivoSesiones, 'utf8'))
const ORIGEN = 'http://localhost:5173'
const CHROME = process.env.CHROME_PATH || 'C:/Program Files/Google/Chrome/Application/chrome.exe'

const navegador = await puppeteer.launch({ executablePath: CHROME, headless: true, args: ['--no-sandbox'] })
const resultado = {}

const esperarQuieto = async (pagina) => {
  try { await pagina.waitForNetworkIdle({ idleTime: 500, concurrency: 1, timeout: 6000 }) } catch { /* websockets o sondeos */ }
  await new Promise(r => setTimeout(r, 400))
}

for (const [rol, s] of Object.entries(sesiones)) {
  const contexto = await navegador.createBrowserContext()
  const pagina = await contexto.newPage()
  await pagina.setViewport({ width: 1366, height: 900 })
  let errores = []
  pagina.on('pageerror', e => errores.push('pageerror: ' + String(e.message || e).slice(0, 200)))
  pagina.on('console', m => {
    if (m.type() !== 'error') return
    const t = m.text()
    // Ruido conocido y ajeno al código: recursos 4xx esperados (p. ej. sin CV) y el WebSocket al cerrar la pestaña
    if (/status of 40[0-9]|WebSocket|net::ERR_ABORTED|GSI_LOGGER/.test(t)) return
    errores.push('console: ' + t.slice(0, 200))
  })
  pagina.on('response', r => {
    if (r.url().includes('/api/') && r.status() >= 500) errores.push(`HTTP ${r.status()} ${r.url().replace(/^.*\/api/, '/api')}`)
  })

  if (s.token) {
    await pagina.goto(ORIGEN + '/login', { waitUntil: 'domcontentloaded' })
    await pagina.evaluate((token, user) => {
      localStorage.setItem('token', token)
      localStorage.setItem('user', JSON.stringify(user))
    }, s.token, s.user)
  }

  for (const ruta of s.rutas) {
    errores = []
    try {
      await pagina.goto(ORIGEN + ruta, { waitUntil: 'domcontentloaded', timeout: 20000 })
    } catch (e) {
      errores.push('goto: ' + e.message)
    }
    await esperarQuieto(pagina)
    const huella = await pagina.evaluate(() => {
      const textos = (sel) => [...document.querySelectorAll(sel)]
        .map(e => e.textContent.replace(/\s+/g, ' ').trim()).filter(Boolean)
      return {
        url: location.pathname,
        titulos: textos('h1, h2, h3').slice(0, 25),
        botones: textos('button').length,
        enlaces: document.querySelectorAll('a').length,
        campos: document.querySelectorAll('input, select, textarea').length,
        menu: textos('aside a').slice(0, 30),
        errorPantalla: !!document.querySelector('[data-limite-error]'),
        vacia: document.body.innerText.trim().length < 20,
      }
    })
    resultado[`${rol} ${ruta}`] = { ...huella, errores: [...errores] }
    const marca = (errores.length || huella.errorPantalla || huella.vacia) ? 'FALLA' : 'ok   '
    console.log(`${marca} ${rol.padEnd(12)} ${ruta.padEnd(34)} -> ${huella.url}  ${errores.join(' | ').slice(0, 160)}`)
  }
  await contexto.close()
}
await navegador.close()
fs.writeFileSync(archivoSalida, JSON.stringify(resultado, null, 1))
