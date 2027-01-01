import type { RuleError } from './model/rules'

// Every user-visible sentence of the file manager, in one place.
export const MSG = {
  brand: 'Contacto Alien',
  explorer: 'Explorador',
  workspaceRoot: 'Raíz del espacio de trabajo',
  workspaceRootTarget: 'la raíz',
  rootRowTip: 'Selecciona la raíz. Los archivos y carpetas nuevos se crean aquí.',
  newFileIn: (where: string) => `Nuevo archivo en ${where}`,
  newFolderIn: (where: string) => `Nueva carpeta en ${where}`,
  openFromDisk: 'Abrir desde el disco',
  downloadProjectZip: 'Descargar el proyecto como .zip',
  fileNameLabel: 'Nombre del archivo',
  folderNameLabel: 'Nombre de la carpeta',
  emptyTree: 'Todavía no hay archivos. Crea uno o ábrelos desde tu disco.',
  createFile: 'Crear archivo',
  emptyCenter: 'Selecciona un archivo o una carpeta en el explorador',
  loading: 'Cargando archivos',
  loadFailed: 'No se pudieron cargar los archivos.',
  savedBrowser: 'Guardado en este navegador',
  unsavedCount: (n: number) => (n === 1 ? '1 archivo sin guardar' : `${n} archivos sin guardar`),
  fileCount: (n: number) => `${n} ${n === 1 ? 'archivo' : 'archivos'}`,

  save: 'Guardar',
  saveTip: 'Guardar el archivo seleccionado (Ctrl+S)',
  nothingToSave: 'El archivo seleccionado no tiene cambios sin guardar',
  saveAll: 'Guardar todo',
  saveAllTip: (n: number) =>
    `Guardar ${n === 1 ? 'el archivo con cambios' : `los ${n} archivos con cambios`} (Ctrl+Mayús+S)`,
  nothingToSaveAll: 'No hay cambios sin guardar',

  menu: {
    newFile: 'Nuevo archivo',
    newFolder: 'Nueva carpeta',
    rename: 'Renombrar',
    move: 'Mover a…',
    download: 'Descargar',
    downloadProject: 'Descargar proyecto',
    delete: 'Eliminar',
    openFiles: 'Abrir archivos',
    openFolder: 'Abrir carpeta',
    openZip: 'Abrir proyecto .zip',
  },

  cancel: 'Cancelar',
  deleteTitle: (name: string) => `Eliminar ${name}`,
  deleteBody: (isFolder: boolean) =>
    isFolder ? 'Se eliminará la carpeta con todo su contenido.' : 'Se eliminará el archivo.',
  deleteConfirm: 'Eliminar',
  moveTitle: (name: string) => `Mover ${name}`,
  moveBody: 'Elige la carpeta de destino.',
  moveConfirm: 'Mover',
  replaceTitle: 'Reemplazar el espacio de trabajo',
  replaceBody: 'Abrir una carpeta o un .zip reemplaza todos los archivos de este espacio de trabajo.',
  replaceConfirm: 'Reemplazar',

  created: (name: string) => `Se creó ${name}`,
  renamed: (name: string) => `Renombrado a ${name}`,
  moved: (name: string, where: string) => `Se movió ${name} a ${where}`,
  deleted: (name: string) => `Se eliminó ${name}`,
  saved: (name: string) => `Se guardó ${name}`,
  savedAll: (n: number) => (n === 1 ? 'Se guardó 1 archivo' : `Se guardaron ${n} archivos`),
  downloaded: (name: string, unsaved: boolean) =>
    unsaved ? `Se descargó ${name} con los cambios que aún no has guardado` : `Se descargó ${name}`,
  opened: (count: number, left: number) =>
    (count === 1 ? 'Se abrió 1 archivo' : `Se abrieron ${count} archivos`) +
    (left === 0 ? '' : left === 1 ? '; se omitió 1' : `; se omitieron ${left}`),
  nothingOpened: 'No se encontraron archivos .pig, .y o .z.',
  readFailed: 'No se pudieron leer los archivos seleccionados.',
  zipFailed: 'No se pudo leer ese archivo .zip.',
  unexpected: 'Algo salió mal. Inténtalo de nuevo.',

  rules: {
    empty: 'Escribe un nombre.',
    invalidChars: 'El nombre no puede tener barras ni espacios.',
    needsExtension: 'Usa un nombre que termine en .pig, .y o .z.',
    taken: 'Ya existe algo con ese nombre aquí.',
    notFound: 'Ese archivo o carpeta ya no existe.',
    targetNotFolder: 'El destino debe ser una carpeta.',
    intoItself: 'Una carpeta no puede moverse dentro de sí misma ni de una subcarpeta suya.',
  } satisfies Record<RuleError, string>,
}
