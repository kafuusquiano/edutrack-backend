// Prueba de «Renovar convenio» en la pantalla de Convenios (uso: node convenios.mjs <carpeta>)
import fs from 'node:fs'
import puppeteer from 'puppeteer-core'
const salida = process.argv[2]; fs.mkdirSync(salida, { recursive: true })
const API = 'http://localhost:8081/api', ORIGEN = 'http://localhost:5174'
const login = await (await fetch(API + '/auth/login', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ email: 'coordinador@edutrack.com', password: 'admin123' }) })).json()
const { token } = login.data
const me = (await (await fetch(API + '/auth/me', { headers: { Authorization: 'Bearer ' + token } })).json()).data
const nav = await puppeteer.launch({ executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe', headless: true, args: ['--no-sandbox'] })
for (const [n, v] of [['escritorio', { width: 1366, height: 800 }], ['movil', { width: 375, height: 812, isMobile: true, hasTouch: true }]]) {
  const p = await nav.newPage(); await p.setViewport(v)
  const errores = []; p.on('pageerror', e => errores.push(e.message))
  await p.goto(ORIGEN + '/login', { waitUntil: 'domcontentloaded' })
  await p.evaluate((t, u) => { localStorage.setItem('token', t); localStorage.setItem('user', JSON.stringify(u)) }, token, me)
  await p.goto(ORIGEN + '/coordinador/convenios', { waitUntil: 'networkidle2' })
  await p.screenshot({ path: `${salida}/${n}_lista.png` })
  const botones = await p.$$('button[aria-label^="Renovar convenio"]')
  console.log(n, 'botones Renovar:', botones.length)
  await botones[0].click(); await new Promise(r => setTimeout(r, 500))
  console.log(n, 'diálogo:', await p.evaluate(() => document.querySelector('[role="dialog"]')?.innerText.replace(/\s+/g, ' ').slice(0, 260)))
  await p.screenshot({ path: `${salida}/${n}_dialogo.png` })
  console.log(n, 'errores:', errores)
  await p.close()
}
await nav.close()
