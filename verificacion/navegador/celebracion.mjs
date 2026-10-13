// Prueba de la celebración de práctica finalizada en el Inicio del estudiante (uso: node celebracion.mjs <carpeta>)
import fs from 'node:fs'
import puppeteer from 'puppeteer-core'
const salida = process.argv[2]; fs.mkdirSync(salida, { recursive: true })
const s = JSON.parse(fs.readFileSync('sesiones.json', 'utf8')).ESTUDIANTE
const ORIGEN = process.env.ORIGEN || 'http://localhost:5174'
const nav = await puppeteer.launch({ executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe', headless: true, args: ['--no-sandbox'] })
for (const [n, v] of [['escritorio', { width: 1366, height: 768 }], ['movil', { width: 375, height: 812, isMobile: true, hasTouch: true }]]) {
  const p = await nav.newPage(); await p.setViewport(v)
  const errores = []; p.on('pageerror', e => errores.push(e.message)); p.on('console', m => m.type() === 'error' && errores.push(m.text()))
  await p.goto(ORIGEN + '/login', { waitUntil: 'domcontentloaded' })
  await p.evaluate((t, u) => { localStorage.clear(); localStorage.setItem('token', t); localStorage.setItem('user', JSON.stringify(u)) }, s.token, s.user)
  await p.goto(ORIGEN + '/estudiante/dashboard', { waitUntil: 'networkidle2' })
  await new Promise(r => setTimeout(r, 900))
  await p.screenshot({ path: `${salida}/${n}_1_confeti.png` })
  const dialogo = await p.evaluate(() => document.querySelector('[role="dialog"]')?.innerText.replace(/\s+/g, ' ').slice(0, 300) || null)
  const lienzo = await p.evaluate(() => !!document.querySelector('canvas.ui-confeti'))
  console.log(n, 'diálogo:', dialogo, '| confeti:', lienzo)
  await new Promise(r => setTimeout(r, 2500))
  await p.screenshot({ path: `${salida}/${n}_2_dialogo.png` })
  // Cerrar y recargar: no debe volver a aparecer
  await p.keyboard.press('Escape'); await new Promise(r => setTimeout(r, 400))
  await p.reload({ waitUntil: 'networkidle2' }); await new Promise(r => setTimeout(r, 800))
  console.log(n, 'tras recargar, diálogo:', await p.evaluate(() => !!document.querySelector('[role="dialog"]')), '| errores:', errores.filter(e => !/WebSocket|40[0-9]/.test(e)))
  await p.close()
}
await nav.close()
