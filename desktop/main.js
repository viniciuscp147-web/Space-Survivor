// Space Survivor no computador (Electron): abre o jogo (desktop.html,
// copiado para index.html na geração) numa janela própria.
const { app, BrowserWindow, Menu, shell, ipcMain } = require('electron');
const path = require('path');
const http = require('http');

// Login só com Google, sem criar senha: o jogo roda em file://, onde o
// Firebase recusa o popup do Google. O botão abre a página hospedada da
// conta no navegador do computador; a pessoa entra com o Google lá e a
// página devolve a entrada para um retorno local temporário
// (127.0.0.1, porta sorteada, código de conferência), que entrega ao
// jogo para entrar com signInWithCredential. O token nunca vai para log
// nem fica guardado em disco.
let googleServer = null;
ipcMain.handle('ss-google-login', (_event, state) => {
  return new Promise((resolve) => {
    if (googleServer) { try { googleServer.close(); } catch (e) {} googleServer = null; }
    const finish = (value) => {
      if (googleServer) { try { googleServer.close(); } catch (e) {} googleServer = null; }
      resolve(value);
    };
    const timer = setTimeout(() => finish(null), 5 * 60 * 1000);
    googleServer = http.createServer((req, res) => {
      try {
        const url = new URL(req.url, 'http://127.0.0.1');
        if (url.pathname !== '/callback') { res.writeHead(404); res.end(); return; }
        const idToken = url.searchParams.get('id_token') || '';
        const returnedState = url.searchParams.get('state') || '';
        res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' });
        res.end('<!DOCTYPE html><html lang="pt-BR"><meta charset="utf-8">' +
          '<title>Space Survivor</title>' +
          '<body style="background:#060A12;color:#E8F6FF;font-family:system-ui;' +
          'display:flex;align-items:center;justify-content:center;min-height:100vh;margin:0">' +
          '<p style="font-size:18px;text-align:center">Pronto! Volte ao Space Survivor:<br>' +
          'você já está conectado com o Google.</p></body></html>');
        clearTimeout(timer);
        finish(idToken && returnedState === state
          ? { idToken, state: returnedState } : null);
      } catch (e) {
        res.writeHead(400); res.end();
      }
    });
    googleServer.on('error', () => { clearTimeout(timer); finish(null); });
    googleServer.listen(0, '127.0.0.1', () => {
      const port = googleServer.address().port;
      const url = 'https://viniciuscp147-web.github.io/Space-Survivor/conta.html' +
        '?app=electron&state=' + encodeURIComponent(state || '') + '&port=' + port;
      shell.openExternal(url);
    });
  });
});

function criarJanela() {
  const janela = new BrowserWindow({
    width: 1280,
    height: 800,
    minWidth: 800,
    minHeight: 500,
    backgroundColor: '#060A12',
    autoHideMenuBar: true,
    icon: path.join(__dirname, 'icon.png'),
    webPreferences: {
      nodeIntegration: false,
      contextIsolation: true,
      preload: path.join(__dirname, 'preload.js')
    }
  });
  Menu.setApplicationMenu(null);

  // Qualquer endereço http/https abre no navegador do computador, nunca
  // numa janela do Electron nem trocando a tela do jogo.
  janela.webContents.setWindowOpenHandler(({ url }) => {
    if (url.startsWith('https://') || url.startsWith('http://')) {
      shell.openExternal(url);
    }
    return { action: 'deny' };
  });
  janela.webContents.on('will-navigate', (event, url) => {
    if (!url.startsWith('file://')) {
      event.preventDefault();
      if (url.startsWith('https://') || url.startsWith('http://')) {
        shell.openExternal(url);
      }
    }
  });

  janela.loadFile(path.join(__dirname, 'index.html'));
}

app.whenReady().then(() => {
  criarJanela();
  app.on('activate', () => {
    if (BrowserWindow.getAllWindows().length === 0) criarJanela();
  });
});

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit();
});
