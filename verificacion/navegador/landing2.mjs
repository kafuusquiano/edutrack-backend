// Prueba de la portada rediseñada: desbordes, enlaces a secciones, pestañas, preguntas, consola y capturas
// Uso: node landing2.mjs <carpeta>   (frontend 5173)
import fs from 'node:fs'
import puppeteer from 'puppeteer-core'
const salida = process.argv[2]; fs.mkdirSync(salida, { recursive: true })
const ORIGEN = process.env.ORIGEN || 'http://localhost:5173'
const espera = (ms) => new Promise(r => setTimeout(r, ms))
const VISTAS = { escritorio: { width: 1366, height: 800 }, tableta: { width: 820, height: 1180, isMobile: true, hasTouch: true }, movil: { width: 412, height: 915, isMobile: true, hasTouch: true, deviceScaleFactor: 2 } }
const nav = await puppeteer.launch({ executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe', headless: true, args: ['--no-sandbox'] })
for (const [n, v] of Object.entries(VISTAS)) {
  const p = await nav.newPage(); await p.setViewport(v)
  const msgs = []; p.on('console', m => ['error', 'warn', 'warning'].includes(m.type()) && msgs.push(m.text().slice(0, 160))); p.on('pageerror', e => msgs.push('pageerror ' + e.message))
  await p.goto(ORIGEN + '/', { waitUntil: 'networkidle2' }); await espera(900)
  const desborde = await p.evaluate(() => { const a = document.documentElement.clientWidth; return [...document.querySelectorAll('.lnd *')].filter(e => { const r = e.getBoundingClientRect(); return r.width && r.right > a + 1 }).slice(0, 5).map(e => e.className) })
  // Recorre la página para que aparezcan todos los bloques y saca capturas por pantalla
  const alto = await p.evaluate(() => document.documentElement.scrollHeight)
  for (let y = 0, i = 0; y < alto; y += v.height * 0.9, i++) { await p.evaluate(yy => window.scrollTo(0, yy), y); await espera(450); await p.screenshot({ path: `${salida}/${n}_${String(i).padStart(2, '0')}.png` }) }
  // Pestañas de las partes y una pregunta
  await p.evaluate(() => document.querySelector('#lnd-tab-empresa')?.click()); await espera(300)
  const tab = await p.evaluate(() => document.querySelector('#lnd-tab-empresa')?.getAttribute('aria-selected'))
  await p.evaluate(() => document.querySelector('.lnd-pregunta summary')?.click()); await espera(200)
  const faq = await p.evaluate(() => document.querySelector('.lnd-pregunta')?.open)
  // Enlaces de la barra (o del menú en móvil)
  const enlaces = []
  for (const id of ['funcionalidades', 'partes', 'como-funciona']) {
    await p.evaluate(() => window.scrollTo(0, 0)); await espera(300)
    if (v.width < 1081) { await p.evaluate(() => document.querySelector('.pub-nav__menu')?.click()); await espera(400) }
    await p.evaluate((id) => [...document.querySelectorAll(`a[href="#${id}"]`)].find(a => a.offsetParent)?.click(), id); await espera(1300)
    enlaces.push(`${id}:${await p.evaluate(i => Math.round(document.getElementById(i).getBoundingClientRect().top), id)}`)
  }
  console.log(n, '| alto', alto, '| desborde', JSON.stringify(desborde), '| pestaña empresa', tab, '| pregunta abierta', faq, '| enlaces', enlaces.join(' '), '| consola', JSON.stringify(msgs))
  await p.close()
}
await nav.close()
