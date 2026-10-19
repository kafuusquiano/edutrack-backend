// Prueba del idioma: elegir English en Configuración traduce el sistema, persiste al recargar,
// las páginas públicas siguen en español y volver a Español restaura los textos.
import puppeteer from 'puppeteer-core'
const OUT = process.argv[2], API = 'http://localhost:8081/api', ORIGEN = 'http://localhost:5174'
const ROL = process.env.ROL || 'estudiante1@test.com:estudiante123:/estudiante'
const [email, password, base] = ROL.split(':')
const r = await (await fetch(API + '/auth/login', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ email, password }) })).json()
const me = (await (await fetch(API + '/auth/me', { headers: { Authorization: 'Bearer ' + r.data.token } })).json()).data
const b = await puppeteer.launch({ executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe', headless: true })
const g = await b.newPage(); await g.setViewport({ width: 1366, height: 900 })
const errores = []; g.on('pageerror', e => errores.push(e.message))
const esperar = (ms) => new Promise(z => setTimeout(z, ms))
const ver = () => g.evaluate(() => ({ lang: document.documentElement.lang, menu: [...document.querySelectorAll('.riel__texto')].slice(0, 4).map(e => e.textContent), titulo: document.querySelector('h1')?.textContent }))
await g.goto(ORIGEN + '/login', { waitUntil: 'domcontentloaded' })
await g.evaluate((t, u) => { localStorage.setItem('token', t); localStorage.setItem('user', JSON.stringify(u)); localStorage.setItem('edutrack-idioma', 'es'); for (let i = 1; i < 80; i++) localStorage.setItem('edutrack-practica-celebrada-' + i, '1') }, r.data.token, me)
const conf = base === '/admin' ? '/coordinador/configuracion' : base + '/configuracion'
await g.goto(ORIGEN + conf, { waitUntil: 'load' }); await esperar(2500)
console.log('es', await ver())
const op = await g.$$('.cfg-preferencia:nth-child(2) .ui-segmentado__opcion'); await op[1].click(); await esperar(1500)
console.log('en', await ver())
await g.screenshot({ path: OUT + '/config_en.png', fullPage: true })
await g.reload({ waitUntil: 'load' }); await esperar(2500)
console.log('en tras recargar', await ver())
await g.goto(ORIGEN + '/', { waitUntil: 'load' }); await esperar(1000)
console.log('portada', await g.evaluate(() => ({ lang: document.documentElement.lang, nav: document.querySelector('.pub-nav__enlace')?.textContent })))
await g.goto(ORIGEN + conf, { waitUntil: 'load' }); await esperar(2500)
const op2 = await g.$$('.cfg-preferencia:nth-child(2) .ui-segmentado__opcion'); await op2[0].click(); await esperar(1200)
console.log('vuelta a es', await ver())
console.log('errores', errores)
await b.close()
