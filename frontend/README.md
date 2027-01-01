# Contacto Alien: frontend

Editor web de los lenguajes `.pig`, `.y` y `.z`. Permite organizar archivos, escribir con colores y errores en vivo,
ver el árbol, las tablas, las cuartetas y el código generado, y ejecutar un `.pig` en C o en RISC-V.

React 19 + TypeScript (estricto) + Vite, con Material UI y lucide-react.

## Cómo correrlo

Requiere Node.js 20.19+ (o 22.12+), npm y la API del backend en el puerto 8080.

```bash
npm install
npm run dev      # http://localhost:5173
npm run build    # tsc + build de producción en dist/
npm run lint     # oxlint
```

Vite envía `/api` a `http://localhost:8080`. Para usar otra dirección: `API_TARGET=http://localhost:8081 npm run dev`.

Los archivos se guardan en el `localStorage` del navegador. La primera vez aparecen ejemplos; para volver a ellos, borre
la clave `contacto-alien.files.v2`.

## Qué se puede hacer

| Acción | Cómo |
|---|---|
| Ejecutar el archivo seleccionado | **Ejecutar** o Ctrl+Enter |
| Elegir C o RISC-V | Selector **Ejecutar en**, en la consola |
| Descargar el código generado | Pestañas **Código C** (`.c`) y **RISC-V** (`.s`) |
| Guardar el archivo | **Guardar** o Ctrl+S |
| Guardar todo | **Guardar todo** o Ctrl+Mayús+S |
| Descargar un archivo, una carpeta o el proyecto | Menú del explorador; usa el texto del editor, aunque no esté guardado |
| Abrir archivos, una carpeta o un `.zip` | Botón **Abrir desde el disco** |

El `.zip` incluye las carpetas vacías, y se conservan al abrirlo.

## Estructura

```
src/
  main.tsx                arranque
  app/                    tema, barras, panel central y atajos; App.tsx elige el repositorio y las API
  features/files/
    model/                archivos, carpetas y sus reglas, sin React
    data/                 FileRepository y LocalFileRepository (localStorage)
    io/                   leer del disco y armar o leer un .zip
    state/                FilesProvider y useFiles; guarda también los borradores
    ui/                   explorador, menús, diálogos y botones de guardar
  features/editor/        editor con colores (usa /api/tokenize)
  features/execution/
    model/                formas de la API y destinos de ejecución (C y RISC-V)
    data/                 CompilerApi y HttpCompilerApi
    state/                ExecutionProvider y useExecution
    ui/                   panel de resultados: árbol, tablas, GeneratedCodeView, consola y errores
  shared/                 tema, componentes comunes y descargas
```

## Responsabilidad de cada capa

- **model/**: datos y reglas como funciones puras. No depende de React ni del almacenamiento.
- **data/**: dónde viven los datos. Cada puerta es una interfaz (`FileRepository`, `CompilerApi`, `EditorApi`).
- **state/**: estado de la pantalla y acciones. Traduce los errores a mensajes.
- **ui/**: muestra el estado y avisa qué pidió el usuario.

Los textos que ve el usuario están en el `messages.ts` de cada módulo.
