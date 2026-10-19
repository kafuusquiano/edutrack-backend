// Capturas reales del sistema para la portada (pantallas con datos de prueba, sin animaciones)
// Uso: node capturas_producto.mjs <carpeta>   (frontend 5173 + API 8080)
import fs from 'node:fs'
import puppeteer from 'puppeteer-core'
const salida = process.argv[2]; fs.mkdirSync(salida, { recursive: true })
const API = process.env.API || 'http://localhost:8080/api', ORIGEN = process.env.ORIGEN || 'http://localhost:5173'
const QUIETO = '*,*::before,*::after{animation:none!important;transition:none!important;caret-color:transparent!important} .ci-controles{display:none!important} [class*="chat-widget"],[class*="ChatWidget"],.cw-boton,.edubot-flotante,.chatwidget__fab{display:none!important}'
const PANTALLAS = [
  ['estudiante1@test.com', 'estudiante123', '/estudiante/dashboard', 'estudiante'],
  ['empresa1@test.com', 'empresa123', '/empresa/dashboard', 'empresa'],
  ['coordinador@edutrack.com', 'admin123', '/coordinador/dashboard', 'coordinacion'],
  ['coordinador@edutrack.com', 'admin123', '/coordinador/solicitudes', 'solicitudes'],
]
const nav = await puppeteer.launch({ executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe', headless: true, args: ['--no-sandbox'] })
for (const [email, password, ruta, nombre] of PANTALLAS) {
  const r = await (await fetch(API + '/auth/login', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ email, password }) })).json()
  const me = (await (await fetch(API + '/auth/me', { headers: { Authorization: 'Bearer ' + r.data.token } })).json()).data
  const ctx = await nav.createBrowserContext(); const p = await ctx.newPage()
  await p.setViewport({ width: 1280, height: 800, deviceScaleFactor: 2 })
  await p.goto(ORIGEN + '/login', { waitUntil: 'domcontentloaded' })
  await p.evaluate((t, u) => { localStorage.setItem('token', t); localStorage.setItem('user', JSON.stringify(u)); for (let i = 1; i < 80; i++) localStorage.setItem('edutrack-practica-celebrada-' + i, '1') }, r.data.token, me)
  await p.goto(ORIGEN + ruta, { waitUntil: 'networkidle2' })
  await p.addStyleTag({ content: QUIETO })
  await new Promise(z => setTimeout(z, 1200))
  await p.screenshot({ path: `${salida}/${nombre}.png` })
  console.log('ok', nombre)
  await ctx.close()
}
await nav.close()
