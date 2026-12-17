// Preload script: bridges Electron IPC to the renderer via contextBridge.
const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWindow('electronAPI', {
  readFile: (filePath) => ipcRenderer.invoke('desktop:read-file', filePath),
  writeFile: (filePath, content) => ipcRenderer.invoke('desktop:write-file', filePath, content),
  chooseFolder: () => ipcRenderer.invoke('desktop:choose-folder')
});
