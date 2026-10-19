// Capturas de las páginas públicas en 1366, 820 y 412 px contra el preview en 5174; avisa desbordes y errores de consola.
import puppeteer from 'puppeteer-core'
const OUT = process.argv[2]
const b = await puppeteer.launch({ executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe', headless: true, args: ['--no-sandbox'] })
for (const [nombre, vp] of [['1366', { width: 1366, height: 900 }], ['820', { width: 820, height: 1100 }], ['412', { width: 412, height: 900, isMobile: true, hasTouch: true, deviceScaleFactor: 1 }]]) {
  for (const ruta of ['/', '/contacto', '/terminos', '/verificar/XXXX-XXXX-XXXX']) {
    const g = await b.newPage(); await g.setViewport(vp)
    const errores = []
    g.on('pageerror', e => errores.push(String(e.message)))
    g.on('console', m => { if (m.type() === 'error' && !/status of 40|GSI/.test(m.text())) errores.push(m.text().slice(0, 150)) })
    await g.goto('http://localhost:5174' + ruta, { waitUntil: 'networkidle2' })
    await g.addStyleTag({ content: '*,*::before,*::after{transition:none!important;animation:none!important}.con-aparicion [data-aparecer],.con-aparicion [data-aparecer-hijo]{opacity:1!important}' })
    await new Promise(r => setTimeout(r, 500))
    const desborde = await g.evaluate(() => document.documentElement.scrollWidth - window.innerWidth)
    const archivo = `${OUT}/${nombre}${ruta === '/' ? '_inicio' : ruta.split('/')[1]}.png`
    await g.screenshot({ path: archivo, fullPage: true })
    console.log(nombre, ruta, 'desborde', desborde, errores.length ? errores : '')
    await g.close()
  }
}
await b.close()
