// Every user-visible sentence of the execution panel, in one place.
export const MSG = {
  run: 'Ejecutar',
  running: 'Ejecutando',
  runTip: (name: string) => `Analizar ${name}`,
  runDisabled: 'Selecciona un archivo .y, .z o .pig para ejecutarlo',

  results: 'Resultados',
  tabs: {
    ast: 'Árbol',
    symbols: 'Tabla de símbolos',
    types: 'Tabla de tipos',
    quadruples: 'Cuartetas',
    code: 'Código 3D',
    errors: 'Errores',
  },
  resizePanel: 'Cambiar el alto del panel de resultados',
  resultOf: (path: string, language: string) => `${path} · ${language}`,
  liveOf: (path: string, status: 'checking' | 'done' | 'failed') =>
    status === 'checking' ? `${path} · validando…` : status === 'failed' ? `${path} · no se pudo validar` : path,
  jumpTip: 'Ir a la línea del error',
  fileMissing: (path: string) => `${path} no está en el espacio de trabajo.`,
  validation: (status: 'checking' | 'done' | 'failed', errors: number) =>
    status === 'checking'
      ? 'Validando…'
      : status === 'failed'
        ? 'No se pudo validar: revisa que la API esté en ejecución'
        : errors === 0
          ? 'Sin errores'
          : errors === 1
            ? '1 error'
            : `${errors} errores`,

  idle: 'Presiona Ejecutar para analizar el archivo seleccionado.',
  waiting: 'Analizando…',
  noTree: 'No hay árbol: corrige primero los errores léxicos y sintácticos.',
  noTable: 'No hay tabla: corrige primero los errores léxicos y sintácticos.',
  noQuadruples: 'No se generan cuartetas porque hay errores. Corrígelos y vuelve a ejecutar.',
  noCode: 'No se genera código de tres direcciones porque hay errores. Corrígelos y vuelve a ejecutar.',
  emptyTable: 'La tabla está vacía.',
  emptyCode: 'El archivo no genera código.',
  noErrors: 'Sin errores',
  astImage: 'Árbol de sintaxis abstracta',
  treeFallback: 'No se pudo dibujar el árbol; se muestra como lista.',
  drawing: 'Dibujando el árbol…',
  dragHint: 'Arrastra o usa la rueda para desplazarte',
  zoomIn: 'Acercar',
  zoomOut: 'Alejar',
  zoomFit: 'Ajustar al panel',
  location: (line: number, column: number) => `línea ${line}, columna ${column}`,

  columns: {
    name: 'Nombre',
    category: 'Categoría',
    type: 'Tipo',
    scope: 'Ámbito',
    line: 'Línea',
    column: 'Columna',
    detail: 'Detalle',
    phase: 'Fase',
    message: 'Mensaje',
    index: '#',
    op: 'Operador',
    arg1: 'Argumento 1',
    arg2: 'Argumento 2',
    result: 'Resultado',
  },

  serverDown: 'No se pudo conectar con el servidor del compilador. Revisa que la API esté en ejecución.',
  unexpected: 'Algo salió mal al ejecutar. Inténtalo de nuevo.',
}
