// Entrada en frío a /#seccion (página nueva, no navegación dentro de la misma)
import puppeteer from 'puppeteer-core'
const nav = await puppeteer.launch({ executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe', headless: true, args: ['--no-sandbox'] })
for (const [n, v] of [['laptop', { width: 1366, height: 640 }], ['movil', { width: 375, height: 812, isMobile: true, hasTouch: true }]]) {
  for (const id of ['partes', 'como-funciona', 'funcionalidades']) {
    const p = await nav.newPage(); await p.setViewport(v)
    await p.goto(`http://localhost:5173/#${id}`, { waitUntil: 'networkidle0' })
    await new Promise(r => setTimeout(r, 1800))
    console.log(n, id, await p.evaluate(i => Math.round(document.getElementById(i).getBoundingClientRect().top), id))
    await p.close()
  }
}
await nav.close()
