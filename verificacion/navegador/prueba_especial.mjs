// Pruebas puntuales en Chrome con la sesión de estudiante1.
//   node prueba_especial.mjs limite   -> Calendario falla a propósito (build de prueba): aviso de error y el resto sigue
//   node prueba_especial.mjs modulos  -> backend con ofertas y asistente apagados: fuera del menú, ruta al inicio, sin EduBot
import puppeteer from 'puppeteer-core'
import fs from 'node:fs'

const modo = process.argv[2]
const ses = JSON.parse(fs.readFileSync(new URL('./sesiones.json', import.meta.url), 'utf8')).ESTUDIANTE
const O = 'http://localhost:5173'
const nav = await puppeteer.launch({ executablePath: process.env.CHROME_PATH || 'C:/Program Files/Google/Chrome/Application/chrome.exe', headless: true })
const p = await nav.newPage()
const quieto = async () => { try { await p.waitForNetworkIdle({ idleTime: 500, concurrency: 1, timeout: 6000 }) } catch {} }
await p.goto(O + '/login', { waitUntil: 'domcontentloaded' })
await p.evaluate((t, u) => { localStorage.setItem('token', t); localStorage.setItem('user', JSON.stringify(u)) }, ses.token, ses.user)

let ok = true
const check = (nombre, cond, extra = '') => { console.log(`${cond ? 'OK   ' : 'FALLA'} ${nombre} ${extra}`); ok &&= cond }

if (modo === 'limite') {
  await p.goto(O + '/estudiante/calendario', { waitUntil: 'domcontentloaded' }); await quieto()
  const aviso = await p.$eval('[data-limite-error]', e => e.getAttribute('data-limite-error')).catch(() => null)
  check('Calendario roto muestra el aviso de su feature', aviso === 'calendario', `(${aviso})`)
  check('el aviso ofrece Reintentar e Ir al inicio', await p.evaluate(() =>
    !!document.querySelector('.limite-error button') && document.querySelector('.limite-error a')?.getAttribute('href') === '/estudiante/dashboard'))
  await p.goto(O + '/estudiante/horas', { waitUntil: 'domcontentloaded' }); await quieto()
  check('las demás pantallas siguen funcionando', !(await p.$('[data-limite-error]')) &&
    (await p.evaluate(() => document.querySelectorAll('aside a').length)) > 5)
}

if (modo === 'modulos') {
  await p.goto(O + '/estudiante/dashboard', { waitUntil: 'domcontentloaded' }); await quieto()
  const menu = await p.$$eval('aside a', as => as.map(a => a.textContent.trim()))
  check('Ofertas fuera del menú', !menu.some(t => t.includes('Ofertas')), JSON.stringify(menu))
  check('EduBot fuera del menú', !menu.some(t => t.includes('EduBot')))
  check('Calendario sigue en el menú (activo)', menu.some(t => t.includes('Calendario')))
  check('sin EduBot flotante', !(await p.$('[class*="chatwidget"]')))
  await p.goto(O + '/estudiante/ofertas', { waitUntil: 'domcontentloaded' }); await quieto()
  check('la ruta de un módulo apagado lleva al inicio', p.url().endsWith('/estudiante/dashboard'), p.url())
}
await nav.close()
process.exit(ok ? 0 : 1)
