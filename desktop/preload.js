// Ponte do jogo para o login com Google sem senha no computador:
// o jogo pede, o processo principal abre a página da conta no navegador
// e espera a volta local, devolvendo a entrada para o jogo entrar direto.
const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('SSDesktop', {
  googleLogin: (state) => ipcRenderer.invoke('ss-google-login', state)
});
