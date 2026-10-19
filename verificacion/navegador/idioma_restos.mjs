// Recorre las pantallas de cada rol con la interfaz en inglés y lista los textos que siguen en español
// (texto visible, aria-label, placeholder y title). Uso: node idioma_restos.mjs [ROL...]  (sesiones.json del último recorrido)
import fs from 'node:fs'
import puppeteer from 'puppeteer-core'
const ORIGEN = process.env.ORIGEN || 'http://localhost:5174'
const sesiones = JSON.parse(fs.readFileSync(new URL('./sesiones.json', import.meta.url), 'utf8'))
const roles = process.argv.slice(2).length ? process.argv.slice(2) : Object.keys(sesiones).filter(r => r !== 'publico')
// Palabras y signos que delatan español (no aparecen en inglés)
const ES = /[¿¡ñÑáéíóú]|\b(de|del|la|las|los|el|un|una|en|con|para|por|sin|tu|tus|mis|aún|ver|todas?|todos?|horas?|práctica|solicitud|empresa|estudiante|pendiente|aprobad[ao]s?|rechazad[ao]s?|guardar|cancelar|cerrar|enviar|buscar|nueva?|sí|no hay|aquí)\b/i
// Datos de prueba que vienen de la BD (nombres, empresas, carreras): no son interfaz
const DATOS = /García|Ramírez|Mendoza|Torres|Vega|López|Soto|Ríos|Tech Solutions|Innovatek|Institución Demo|Ingeniería|Administración|Coordinador EduTrack|Sup Navegador|Plataforma EduTrack|Convenio marco|@/
const b = await puppeteer.launch({ executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe', headless: true })
for (const rol of roles) {
  const s = sesiones[rol]
  const ctx = await b.createBrowserContext(); const g = await ctx.newPage(); await g.setViewport({ width: 1366, height: 900 })
  await g.goto(ORIGEN + '/login', { waitUntil: 'domcontentloaded' })
  await g.evaluate((t, u) => { localStorage.setItem('token', t); localStorage.setItem('user', JSON.stringify(u)); localStorage.setItem('edutrack-idioma', 'en'); for (let i = 1; i < 80; i++) localStorage.setItem('edutrack-practica-celebrada-' + i, '1') }, s.token, s.user)
  for (const ruta of s.rutas) {
    try { await g.goto(ORIGEN + ruta, { waitUntil: 'networkidle2', timeout: 15000 }) } catch { /* sondeos */ }
    await new Promise(z => setTimeout(z, 900))
    const textos = await g.evaluate(() => {
      const fuera = (n) => n.closest('script,style,[aria-hidden="true"] svg')
      const out = new Set()
      const w = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT)
      while (w.nextNode()) { const n = w.currentNode; const v = n.textContent.trim(); if (v && !fuera(n.parentElement)) out.add(v) }
      document.querySelectorAll('[aria-label],[placeholder],[title]').forEach(e => ['aria-label', 'placeholder', 'title'].forEach(a => { const v = e.getAttribute(a); if (v) out.add(`[${a}] ${v}`) }))
      out.add(`[title] ${document.title}`)
      return [...out]
    })
    const restos = textos.filter(x => ES.test(x) && !DATOS.test(x) && x.length < 300)
    if (restos.length) console.log(`\n## ${rol} ${ruta}\n` + restos.map(r => '  ' + r.replace(/\s+/g, ' ')).join('\n'))
  }
  await ctx.close()
}
await b.close()
