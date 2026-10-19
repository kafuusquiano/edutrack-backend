// Recorre todas las pantallas de cada rol en el servidor de desarrollo (5173 + API 8080) y junta los errores y
// avisos de la consola (React, React Router, Google…), sin agrupar ruido: sirve para dejar la consola limpia.
// Uso: node consola.mjs <salida.json>
import fs from 'node:fs'
import puppeteer from 'puppeteer-core'
const salida = process.argv[2]
const API = process.env.API || 'http://localhost:8080/api', ORIGEN = process.env.ORIGEN || 'http://localhost:5173'
const sidebar = fs.readFileSync(new URL('../../../edutrack-frontend-/src/app/layout/Sidebar/Sidebar.jsx', import.meta.url), 'utf8')
const menus = {}
for (const m of sidebar.matchAll(/\[ROLES\.([A-Z_]+)\]: \[([\s\S]*?)\n {2}\]/g)) menus[m[1]] = [...m[2].matchAll(/to: '([^']+)'/g)].map(x => x[1])
const CUENTAS = {
  ESTUDIANTE: ['estudiante1@test.com', 'estudiante123'], EMPRESA: ['empresa1@test.com', 'empresa123'],
  COORDINADOR: ['coordinador@edutrack.com', 'admin123'], ADMIN_INSTITUCION: ['admin@edutrack.com', 'admin123'],
  PLATAFORMA: ['plataforma@edutrack.com', 'Plataforma123!'],
}
const PUBLICAS = ['/', '/login', '/register', '/recuperar-password', '/contacto', '/privacidad', '/terminos', '/verificar/XXXX-XXXX-XXXX']
const nav = await puppeteer.launch({ executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe', headless: true, args: ['--no-sandbox'] })
const resultado = {}
const visitar = async (p, ruta, clave) => {
  const msgs = []
  const oir = m => { if (['error', 'warning', 'warn'].includes(m.type())) msgs.push(`${m.type()}: ${m.text().slice(0, 300)}`) }
  const err = e => msgs.push(`pageerror: ${e.message}`)
  p.on('console', oir); p.on('pageerror', err)
  try { await p.goto(ORIGEN + ruta, { waitUntil: 'networkidle2', timeout: 30000 }) } catch (e) { msgs.push('goto: ' + e.message) }
  await new Promise(r => setTimeout(r, 900))
  p.off('console', oir); p.off('pageerror', err)
  resultado[clave] = msgs
  console.log(`${msgs.length ? 'AVISOS' : 'ok    '} ${clave}  ${msgs.length}`)
}
{ const ctx = await nav.createBrowserContext(); const p = await ctx.newPage(); await p.setViewport({ width: 1366, height: 900 })
  for (const r of PUBLICAS) await visitar(p, r, `publico ${r}`); await ctx.close() }
for (const [rol, [email, password]] of Object.entries(CUENTAS)) {
  const r = await (await fetch(API + '/auth/login', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ email, password }) })).json()
  if (!r.data?.token) { console.log('sin sesión', rol, r.message); continue }
  const me = (await (await fetch(API + '/auth/me', { headers: { Authorization: 'Bearer ' + r.data.token } })).json()).data
  const ctx = await nav.createBrowserContext(); const p = await ctx.newPage(); await p.setViewport({ width: 1366, height: 900 })
  await p.goto(ORIGEN + '/login', { waitUntil: 'domcontentloaded' })
  await p.evaluate((t, u) => { localStorage.setItem('token', t); localStorage.setItem('user', JSON.stringify(u)); for (let i = 1; i < 50; i++) localStorage.setItem('edutrack-practica-celebrada-' + i, '1') }, r.data.token, me)
  for (const ruta of menus[rol] || []) await visitar(p, ruta, `${rol} ${ruta}`)
  await ctx.close()
}
await nav.close()
fs.writeFileSync(salida, JSON.stringify(resultado, null, 1))
