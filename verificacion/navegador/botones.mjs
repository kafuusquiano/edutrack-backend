// Auditoría de botones: en cada pantalla de cada rol pulsa los botones visibles (de a uno, recargando entre
// pulsaciones) y anota los que no hacen nada o dan error. No pulsa acciones que envían o cambian datos.
// Uso: node botones.mjs <salida.json>   (frontend 5173 + API 8080)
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
}
// Acciones que envían o cambian datos, o cierran la sesión: no se pulsan
const PELIGROSO = /eliminar|retirar|enviar|guardar|aprobar|rechazar|finalizar|cerrar sesi|salir|desactivar|activar|confirmar|publicar|postular|subir|invitar|marcar|anular|renovar|crear|restablecer|registrar|asignar|iniciar pr|cancelar pr|descargar|reenviar|ver cv|abrir|archivo/i
const espera = (ms) => new Promise(r => setTimeout(r, ms))
// Huella de lo visible, sin el carrusel (rota solo) ni los contadores en vivo
const huella = (p) => p.evaluate(() => {
  const clon = document.body.cloneNode(true)
  clon.querySelectorAll('.ci, .lpc, .ui-contador, canvas, script').forEach(e => e.remove())
  const exp = [...document.querySelectorAll('[aria-expanded],[aria-selected],[aria-pressed],[aria-current]')].map(e => e.getAttribute('aria-expanded') + e.getAttribute('aria-selected') + e.getAttribute('aria-pressed') + e.getAttribute('aria-current')).join('')
  return location.href + '|' + clon.innerText.length + '|' + clon.innerHTML.length + '|' + exp + '|' + (document.activeElement?.outerHTML || '').slice(0, 80)
})

const nav = await puppeteer.launch({ executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe', headless: true, args: ['--no-sandbox'] })
const resultado = []
for (const [rol, [email, password]] of Object.entries(CUENTAS)) {
  const r = await (await fetch(API + '/auth/login', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ email, password }) })).json()
  const me = (await (await fetch(API + '/auth/me', { headers: { Authorization: 'Bearer ' + r.data.token } })).json()).data
  const ctx = await nav.createBrowserContext(); const p = await ctx.newPage(); await p.setViewport({ width: 1366, height: 900 })
  const errores = []
  p.on('pageerror', e => errores.push('pageerror: ' + e.message))
  p.on('console', m => { if (m.type() === 'error' && !/WebSocket|status of 4\d\d|GSI_LOGGER|ERR_ABORTED/.test(m.text())) errores.push('console: ' + m.text().slice(0, 200)) })
  await p.goto(ORIGEN + '/login', { waitUntil: 'domcontentloaded' })
  await p.evaluate((t, u) => { localStorage.setItem('token', t); localStorage.setItem('user', JSON.stringify(u)); for (let i = 1; i < 80; i++) localStorage.setItem('edutrack-practica-celebrada-' + i, '1') }, r.data.token, me)
  for (const ruta of menus[rol] || []) {
    await p.goto(ORIGEN + ruta, { waitUntil: 'networkidle2' }); await espera(700)
    const etiquetas = await p.evaluate((peligroso) => [...document.querySelectorAll('main button, main [role="tab"]')]
      .filter(b => b.offsetParent && !b.disabled && b.type !== 'submit' && !new RegExp(peligroso, 'i').test((b.innerText || b.getAttribute('aria-label') || '')))
      .map((b, i) => ({ i, t: (b.innerText || b.getAttribute('aria-label') || '').trim().replace(/\s+/g, ' ').slice(0, 50) }))
      .filter((x, i, a) => x.t && a.findIndex(y => y.t === x.t) === i).slice(0, 18), PELIGROSO.source)
    for (const { t } of etiquetas) {
      await p.goto(ORIGEN + ruta, { waitUntil: 'networkidle2' }); await espera(500)
      errores.length = 0
      const antes = await huella(p)
      const pulsado = await p.evaluate((t) => {
        const b = [...document.querySelectorAll('main button, main [role="tab"]')].find(x => x.offsetParent && (x.innerText || x.getAttribute('aria-label') || '').trim().replace(/\s+/g, ' ').slice(0, 50) === t)
        if (!b) return false
        b.scrollIntoView({ block: 'center' }); b.click(); return true
      }, t)
      await espera(700)
      const despues = await huella(p)
      const fila = { rol, ruta, boton: t, pulsado, cambio: antes !== despues, errores: [...errores] }
      if (!pulsado || !fila.cambio || fila.errores.length) { resultado.push(fila); console.log(`REVISAR ${rol} ${ruta} «${t}» cambio=${fila.cambio} ${fila.errores.join(' | ').slice(0, 150)}`) }
    }
    console.log(`ok ${rol} ${ruta} (${etiquetas.length} botones)`)
  }
  await ctx.close()
}
await nav.close()
fs.writeFileSync(salida, JSON.stringify(resultado, null, 1))
