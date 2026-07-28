/*
 * Validação visual real: abre a aplicação no Electron (modo dev) e captura
 * screenshots de todas as rotas, temas, cenários e resoluções-alvo.
 * Uso: electron scripts/capture.cjs <pasta-saida>   (vite dev na porta 5173)
 */
const { app, BrowserWindow } = require('electron')
const fs = require('fs')
const path = require('path')

const OUT = process.argv[2] || path.join(__dirname, 'shots')
const BASE = 'http://localhost:5173/#'

function delay(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms))
}

/** [nome, hash, largura, altura, tema, jsAntesDaCaptura, esperaExtraMs] */
const shots = [
  ['01-leitura-dark-desconectado', '/leitura', 1366, 768, 'dark', '', 800],
  ['02-leitura-light-boasvindas', '/leitura', 1366, 768, 'light', '', 800],
  ['03-leitura-dark-pronto', '/leitura', 1366, 768, 'dark', "window.__oslDispatch({type:'APPLY_SCENARIO',scenario:'pronto'})", 900],
  ['04-leitura-dark-lendo-hp10', '/leitura', 1366, 768, 'dark', "window.__oslDispatch({type:'APPLY_SCENARIO',scenario:'lendo-hp10'})", 900],
  ['05-leitura-light-zerando', '/leitura', 1366, 768, 'light', "window.__oslDispatch({type:'APPLY_SCENARIO',scenario:'zerando'})", 900],
  ['06-leitura-dark-concluido-zerar', '/leitura', 1366, 768, 'dark', "window.__oslDispatch({type:'APPLY_SCENARIO',scenario:'concluido-zerar'})", 900],
  ['07-leitura-dark-falha-mecanica', '/leitura', 1366, 768, 'dark', "window.__oslDispatch({type:'APPLY_SCENARIO',scenario:'falha-mecanica'})", 900],
  ['08-leitura-dark-min-1180x720', '/leitura', 1180, 720, 'dark', "window.__oslDispatch({type:'APPLY_SCENARIO',scenario:'lendo-hp007'})", 900],
  ['09-leitura-light-min-1180x720', '/leitura', 1180, 720, 'light', "window.__oslDispatch({type:'APPLY_SCENARIO',scenario:'concluido-pronto'})", 900],
  ['10-resultados-dark', '/resultados', 1366, 768, 'dark', '', 1000],
  ['11-resultados-light-dosimetros', '/resultados', 1366, 768, 'light',
    "[...document.querySelectorAll('[role=radio]')].find(b=>b.textContent.includes('Dosímetros'))?.click()", 900],
  ['12-resultados-dark-vazio', '/resultados', 1366, 768, 'dark', "window.__oslDispatch({type:'APPLY_SCENARIO',scenario:'resultados-vazios'})", 900],
  ['13-autoteste-dark', '/autoteste', 1366, 768, 'dark', "window.__oslDispatch({type:'APPLY_SCENARIO',scenario:'resultados-preenchidos'})", 900],
  ['14-autoteste-light-falha', '/autoteste', 1366, 768, 'light',
    "window.__oslDispatch({type:'APPLY_SCENARIO',scenario:'autoteste-falha'});" +
    "[...document.querySelectorAll('button')].find(b=>b.textContent.trim()==='Conectar')?.click();" +
    "setTimeout(()=>{[...document.querySelectorAll('button')].find(b=>b.textContent.includes('Iniciar autoteste'))?.click()},1600)",
    10500],
  ['15-config-dark-login', '/configuracoes', 1366, 768, 'dark', "window.__oslDispatch({type:'OPEN_LOGIN',area:'settings'})", 1000],
  ['16-config-light-desbloqueado', '/configuracoes', 1366, 768, 'light', "window.__oslDispatch({type:'LOGIN_SUCCESS'})", 1000],
  ['17-manutencao-dark', '/manutencao', 1366, 768, 'dark',
    "window.__oslDispatch({type:'LOGIN_SUCCESS'});" +
    "setTimeout(()=>{[...document.querySelectorAll('button')].find(b=>b.textContent.trim()==='Conectar')?.click()},400)",
    3200],
  ['18-sobre-dark', '/leitura', 1366, 768, 'dark', "window.__oslDispatch({type:'OPEN_ABOUT'})", 1000],
  ['19-leitura-dark-1440x900', '/leitura', 1440, 900, 'dark', "window.__oslDispatch({type:'CLOSE_ABOUT'});window.__oslDispatch({type:'APPLY_SCENARIO',scenario:'lendo-codigo'})", 900],
  ['20-resultados-dark-sheet', '/resultados', 1366, 768, 'dark',
    "setTimeout(()=>{const r=[...document.querySelectorAll('tbody tr')];r[1]?.dispatchEvent(new MouseEvent('click',{bubbles:true}));r[1]?.click()},500)",
    1500],
]

async function main() {
  fs.mkdirSync(OUT, { recursive: true })
  await app.whenReady()

  const win = new BrowserWindow({
    width: 1366,
    height: 768,
    show: true,
    autoHideMenuBar: true,
    webPreferences: { contextIsolation: false },
  })

  for (const [name, hash, width, height, theme, js, wait] of shots) {
    win.setSize(width, height)
    await win.loadURL(BASE + hash)
    await delay(1400)
    await win.webContents.executeJavaScript(
      `window.__oslDispatch && window.__oslDispatch({type:'SET_THEME',theme:'${theme}'})`,
    )
    if (js) {
      try {
        await win.webContents.executeJavaScript(js)
      } catch (err) {
        console.error('JS falhou em', name, err.message)
      }
    }
    await win.webContents.executeJavaScript("document.querySelector('main')?.scrollTo({top:0})")
    await delay(wait)
    const image = await win.webContents.capturePage()
    fs.writeFileSync(path.join(OUT, name + '.png'), image.toPNG())
    console.log('capturado:', name)
  }

  win.close()
  app.quit()
}

main().catch((err) => {
  console.error(err)
  app.quit()
})
