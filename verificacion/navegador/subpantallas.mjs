// Prueba visual de formularios como subpantalla, panel de confirmación, estados, iconos, banner y logo
// (solo abre y cierra: no envía nada). Uso: node subpantallas.mjs <carpeta>  · API y frontend locales (8080 / 5173)
import fs from 'node:fs'
import puppeteer from 'puppeteer-core'
const salida = process.argv[2]; fs.mkdirSync(salida, { recursive: true })
const API = process.env.API || 'http://localhost:8080/api', ORIGEN = process.env.ORIGEN || 'http://localhost:5173'
const espera = (ms) => new Promise(r => setTimeout(r, ms))
const sesion = async (email, password) => {
  const t = (await (await fetch(API + '/auth/login', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ email, password }) })).json()).data.token
  const u = (await (await fetch(API + '/auth/me', { headers: { Authorization: 'Bearer ' + t } })).json()).data
  return { t, u }
}
const nav = await puppeteer.launch({ executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe', headless: true, args: ['--no-sandbox'] })
const informe = []
const abrir = async (cuenta, vista) => {
  const p = await nav.newPage(); await p.setViewport(vista)
  const errores = []; p.on('pageerror', e => errores.push(e.message))
  p.on('console', m => { if (m.type() === 'error' && !/WebSocket|40[0-9]|ERR_/.test(m.text())) errores.push(m.text()) })
  await p.goto(ORIGEN + '/login', { waitUntil: 'domcontentloaded' })
  await p.evaluate((t, u) => { localStorage.setItem('token', t); localStorage.setItem('user', JSON.stringify(u)); localStorage.setItem('edutrack-practica-celebrada-2', '1'); localStorage.setItem('edutrack-practica-celebrada-3', '1') }, cuenta.t, cuenta.u)
  return { p, errores }
}
const estado = (p) => p.evaluate(() => ({
  titulo: document.title,
  pantallaOculta: document.querySelector('.layout__pantalla')?.hidden ?? null,
  inerte: document.querySelector('.layout__pantalla')?.hasAttribute('inert') ?? null,
  sub: document.querySelector('.ui-sub')?.className || null,
  volver: document.querySelector('.ui-sub__volver')?.textContent.trim() || null,
  fondoOscuro: !!document.querySelector('.ui-dialogo__fondo'),
  foco: document.activeElement?.tagName + (document.activeElement?.id ? '#' : ''),
}))

const coord = await sesion('coordinador@edutrack.com', 'admin123')
const est = await sesion('estudiante1@test.com', 'estudiante123')
for (const [n, vista] of [['escritorio', { width: 1366, height: 800 }], ['movil', { width: 375, height: 812, isMobile: true, hasTouch: true }]]) {
  // Coordinación: Nuevo aviso (subpantalla) y Escape; convenios: Renovar (sub) y Eliminar (panel)
  let { p, errores } = await abrir(coord, vista)
  await p.goto(ORIGEN + '/coordinador/avisos', { waitUntil: 'networkidle2' }); await espera(500)
  informe.push(`${n} · avisos título pestaña: ${(await estado(p)).titulo}`)
  await p.evaluate(() => [...document.querySelectorAll('button')].find(b => /Nuevo aviso/.test(b.textContent))?.click()); await espera(600)
  informe.push(`${n} · Nuevo aviso abierto: ${JSON.stringify(await estado(p))}`)
  await p.screenshot({ path: `${salida}/${n}_nuevo_aviso.png`, fullPage: false })
  await p.keyboard.press('Escape'); await espera(400)
  informe.push(`${n} · tras Escape: ${JSON.stringify(await estado(p))}`)
  await p.goto(ORIGEN + '/coordinador/convenios', { waitUntil: 'networkidle2' }); await espera(500)
  await p.evaluate(() => document.querySelector('button[aria-label^="Eliminar convenio"]')?.click()); await espera(500)
  informe.push(`${n} · Eliminar convenio (panel): ${JSON.stringify(await estado(p))}`)
  await p.screenshot({ path: `${salida}/${n}_panel_confirmacion.png` })
  await p.evaluate(() => [...document.querySelectorAll('.ui-sub button')].find(b => /Cancelar/.test(b.textContent))?.click()); await espera(400)
  await p.evaluate(() => document.querySelector('button[aria-label^="Renovar convenio"]')?.click()); await espera(500)
  informe.push(`${n} · Renovar (sub): ${JSON.stringify(await estado(p))}`)
  await p.screenshot({ path: `${salida}/${n}_renovar.png` })
  await p.evaluate(() => document.querySelector('.ui-sub__volver')?.click()); await espera(400)
  informe.push(`${n} · tras Volver: ${JSON.stringify(await estado(p))}`)
  await p.goto(ORIGEN + '/coordinador/solicitudes', { waitUntil: 'networkidle2' }); await espera(600)
  await p.screenshot({ path: `${salida}/${n}_estados_solicitudes.png` })
  informe.push(`${n} · errores coordinación: ${JSON.stringify(errores)}`)
  await p.close()

  // Estudiante: banner del Inicio, horas (estados) y evaluaciones
  ;({ p, errores } = await abrir(est, vista))
  await p.goto(ORIGEN + '/estudiante/dashboard', { waitUntil: 'networkidle2' }); await espera(900)
  await p.screenshot({ path: `${salida}/${n}_inicio_banner.png` })
  await p.goto(ORIGEN + '/estudiante/evaluaciones', { waitUntil: 'networkidle2' }); await espera(600)
  await p.screenshot({ path: `${salida}/${n}_evaluaciones.png` })
  await p.goto(ORIGEN + '/estudiante/seguimiento', { waitUntil: 'networkidle2' }); await espera(600)
  await p.screenshot({ path: `${salida}/${n}_seguimiento.png` })
  informe.push(`${n} · errores estudiante: ${JSON.stringify(errores)}`)
  await p.close()
}
await nav.close()
console.log(informe.join('\n'))
