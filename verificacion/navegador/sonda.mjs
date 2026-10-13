// Sonda: orden y momento de cada llamada a la API al abrir una pantalla (uso: node sonda.mjs ROL ruta)
import fs from 'node:fs'
import puppeteer from 'puppeteer-core'
const [,, rol, ruta] = process.argv
const s = JSON.parse(fs.readFileSync('sesiones.json', 'utf8'))[rol]
const ORIGEN = process.env.ORIGEN || 'http://localhost:5174'
const nav = await puppeteer.launch({ executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe', headless: true, args: ['--no-sandbox'] })
const p = await nav.newPage()
await p.goto(ORIGEN + '/login', { waitUntil: 'domcontentloaded' })
await p.evaluate((t, u) => { localStorage.setItem('token', t); localStorage.setItem('user', JSON.stringify(u)) }, s.token, s.user)
const t0 = Date.now()
p.on('request', r => { if (r.url().includes('/api/')) console.log(String(Date.now() - t0).padStart(5), r.url().replace(/^.*\/api/, ''), (r.initiator()?.stack?.callFrames || []).slice(0, 4).map(f => f.functionName || '?').join('<')) })
await p.goto(ORIGEN + ruta, { waitUntil: 'networkidle2' })
await new Promise(r => setTimeout(r, 1500))
await nav.close()
