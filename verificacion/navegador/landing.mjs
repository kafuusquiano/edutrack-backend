// Prueba de la portada pública en escritorio, tableta y celular: errores de consola, desbordes horizontales,
// capturas a lo largo del scroll y navegación por secciones (barra, pie y entrada con /#seccion).
// Uso: node landing.mjs <carpeta_salida>
import fs from 'node:fs'
import puppeteer from 'puppeteer-core'

const salida = process.argv[2]
fs.mkdirSync(salida, { recursive: true })
const ORIGEN = 'http://localhost:5173'
const CHROME = process.env.CHROME_PATH || 'C:/Program Files/Google/Chrome/Application/chrome.exe'
const espera = (ms) => new Promise(r => setTimeout(r, ms))

const VISTAS = {
  laptop:  { width: 1366, height: 640 },
  grande:  { width: 1600, height: 900 },
  tableta: { width: 820, height: 1180, isMobile: true, hasTouch: true },
  movil:   { width: 375, height: 812, isMobile: true, hasTouch: true, deviceScaleFactor: 2 },
}

const informe = []
const nav = await puppeteer.launch({ executablePath: CHROME, headless: true, args: ['--no-sandbox'] })
try {
  for (const [nombre, vista] of Object.entries(VISTAS)) {
    const p = await nav.newPage()
    const errores = []
    p.on('console', m => { if (['error', 'warning'].includes(m.type())) errores.push(`${m.type()}: ${m.text()}`) })
    p.on('pageerror', e => errores.push(`pageerror: ${e.message}`))
    await p.setViewport(vista)
    await p.goto(ORIGEN + '/', { waitUntil: 'networkidle0' })
    await espera(800)

    const alto = await p.evaluate(() => document.documentElement.scrollHeight)
    const desborde = await p.evaluate(() => {
      const ancho = document.documentElement.clientWidth
      const malos = [...document.querySelectorAll('body *')].filter(el => {
        const r = el.getBoundingClientRect()
        return r.width > 0 && (r.right > ancho + 1) && getComputedStyle(el).position !== 'fixed'
      }).slice(0, 8).map(el => `${el.tagName.toLowerCase()}.${[...el.classList].join('.')} right=${Math.round(el.getBoundingClientRect().right)}`)
      return { scrollWidth: document.documentElement.scrollWidth, ancho, malos }
    })
    informe.push(`\n## ${nombre} ${vista.width}x${vista.height} · alto total ${alto}`)
    informe.push(`desborde: scrollWidth=${desborde.scrollWidth} ancho=${desborde.ancho}${desborde.malos.length ? '\n  ' + desborde.malos.join('\n  ') : ''}`)

    // Capturas a lo largo del scroll
    const pasos = Math.min(18, Math.ceil(alto / (vista.height * 0.85)))
    for (let i = 0; i <= pasos; i++) {
      const y = Math.round((alto - vista.height) * i / pasos)
      await p.evaluate(yy => window.scrollTo(0, yy), y)
      await espera(700)
      await p.screenshot({ path: `${salida}/${nombre}_${String(i).padStart(2, '0')}.png` })
    }

    // Navegación desde la barra (o el menú) y el pie
    await p.evaluate(() => window.scrollTo(0, 0)); await espera(500)
    for (const id of ['como-funciona', 'partes', 'funcionalidades']) {
      const r = await p.evaluate(async (id) => {
        const visible = [...document.querySelectorAll(`a[href="#${id}"], a[href="/#${id}"]`)].find(a => a.offsetParent)
        if (!visible) return 'sin enlace visible'
        visible.click()
        await new Promise(r => setTimeout(r, 2200))
        const top = document.getElementById(id)?.getBoundingClientRect().top
        return `click ${visible.className || visible.textContent.trim()} -> top ${Math.round(top)} scrollY ${Math.round(window.scrollY)} hash ${location.hash}`
      }, id)
      informe.push(`ir a #${id}: ${r}`)
      await p.screenshot({ path: `${salida}/${nombre}_ir_${id}.png` })
      await p.evaluate(() => window.scrollTo(0, 0)); await espera(400)
    }

    // Foto flotante de funcionalidades (solo con ratón) y fila de las partes con el cursor encima
    if (!vista.isMobile) {
      await p.evaluate(() => document.querySelectorAll('.lx-funcion')[1]?.scrollIntoView({ block: 'center' }))
      await espera(900)
      const caja = await p.evaluate(() => { const r = document.querySelectorAll('.lx-funcion')[1].getBoundingClientRect(); return { x: r.left + r.width * 0.4, y: r.top + r.height / 2 } })
      await p.mouse.move(caja.x - 40, caja.y); await p.mouse.move(caja.x, caja.y, { steps: 8 }); await espera(800)
      const vistaVisible = await p.evaluate(() => document.querySelector('.lx-funciones__vista')?.classList.contains('es-visible'))
      informe.push(`foto flotante visible al pasar el ratón: ${vistaVisible}`)
      await p.screenshot({ path: `${salida}/${nombre}_hover_funciones.png` })
    }

    // Entrada directa con /#funcionalidades
    await p.goto(ORIGEN + '/#funcionalidades', { waitUntil: 'networkidle0' })
    await espera(1500)
    const entrada = await p.evaluate(() => `top ${Math.round(document.getElementById('funcionalidades')?.getBoundingClientRect().top)} scrollY ${Math.round(window.scrollY)}`)
    informe.push(`entrada /#funcionalidades: ${entrada}`)
    await p.screenshot({ path: `${salida}/${nombre}_entrada_hash.png` })

    informe.push(`errores consola: ${errores.length ? '\n  ' + [...new Set(errores)].join('\n  ') : 'ninguno'}`)
    await p.close()
  }
} finally {
  await nav.close()
}
fs.writeFileSync(`${salida}/informe.txt`, informe.join('\n'))
console.log(informe.join('\n'))
