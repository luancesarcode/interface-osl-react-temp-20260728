/* Captura rápida da página de catálogo (#/catalogo) nos dois temas. */
const { app, BrowserWindow } = require('electron')
const fs = require('fs')
const path = require('path')

const OUT = process.argv[2] || path.join(__dirname, 'shots')

function delay(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms))
}

async function main() {
  fs.mkdirSync(OUT, { recursive: true })
  await app.whenReady()
  const win = new BrowserWindow({ width: 1366, height: 768, show: true, autoHideMenuBar: true })
  for (const theme of ['dark', 'light']) {
    await win.loadURL('http://localhost:5173/#/catalogo')
    await delay(1400)
    await win.webContents.executeJavaScript(
      `window.__oslDispatch && window.__oslDispatch({type:'SET_THEME',theme:'${theme}'})`,
    )
    await delay(700)
    const image = await win.webContents.capturePage()
    fs.writeFileSync(path.join(OUT, `catalogo-${theme}.png`), image.toPNG())
    console.log('capturado: catalogo-' + theme)
  }
  win.close()
  app.quit()
}

main().catch((err) => {
  console.error(err)
  app.quit()
})
