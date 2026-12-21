// Space Survivor no computador (Electron): abre o jogo (desktop.html,
// copiado para index.html na geração) numa janela própria.
const { app, BrowserWindow, Menu, shell } = require('electron');
const path = require('path');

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
      contextIsolation: true
    }
  });
  Menu.setApplicationMenu(null);

  // O jogo roda em file://, onde o Firebase recusa o login com Google.
  // O botão "Continuar com o Google" abre a página hospedada da conta
  // (conta.html no GitHub Pages) com window.open: ela tem que abrir no
  // navegador do computador, nunca numa janela do Electron nem trocando
  // a tela do jogo. Qualquer endereço http/https abre fora.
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
