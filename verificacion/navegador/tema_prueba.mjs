// Prueba del selector de tema: el del pie y el de Configuración quedan sincronizados y aplican data-tema.
import puppeteer from 'puppeteer-core'
const OUT = process.argv[2], API = 'http://localhost:8081/api', ORIGEN = 'http://localhost:5174'
const r = await (await fetch(API + '/auth/login', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ email: 'estudiante1@test.com', password: 'estudiante123' }) })).json()
const me = (await (await fetch(API + '/auth/me', { headers: { Authorization: 'Bearer ' + r.data.token } })).json()).data
const b = await puppeteer.launch({ executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe', headless: true })
const g = await b.newPage(); await g.setViewport({ width: 1366, height: 900 })
const errores = []; g.on('pageerror', e => errores.push(e.message))
await g.goto(ORIGEN + '/login', { waitUntil: 'domcontentloaded' })
await g.evaluate((t, u) => { localStorage.setItem('token', t); localStorage.setItem('user', JSON.stringify(u)); localStorage.removeItem('edutrack-tema'); for (let i = 1; i < 80; i++) localStorage.setItem('edutrack-practica-celebrada-' + i, '1') }, r.data.token, me)
await g.goto(ORIGEN + '/estudiante/configuracion', { waitUntil: 'networkidle2' })
const estado = () => g.evaluate(() => ({ tema: document.documentElement.dataset.tema, activos: [...document.querySelectorAll('.ui-segmentado__opcion.es-activa')].map(e => e.textContent.trim()) }))
console.log('inicio', await estado())
await g.click('.layout__pie .ui-segmentado__opcion:nth-of-type(3)')   // oscuro en el pie
console.log('pie→oscuro', await estado())
await g.screenshot({ path: OUT + '/config_oscuro.png', fullPage: true })
const etiquetas = await g.$$('.cfg-rejilla .ui-segmentado__opcion')
await etiquetas[0].click()   // claro en Configuración
console.log('config→claro', await estado())
await g.screenshot({ path: OUT + '/config_claro.png', fullPage: true })
await g.goto(ORIGEN + '/estudiante/dashboard', { waitUntil: 'networkidle2' })
await g.evaluate(() => window.scrollTo(0, document.body.scrollHeight)); await new Promise(z => setTimeout(z, 400))
await g.screenshot({ path: OUT + '/pie.png' })
console.log('errores', errores)
await b.close()
