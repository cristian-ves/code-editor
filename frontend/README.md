# Contacto Alien: frontend (manejo de archivos)

Explorador de archivos `.pig`, `.y` y `.z`: crear, renombrar, mover y eliminar archivos y carpetas; abrir archivos,
una carpeta o un `.zip` desde el disco; descargar un archivo, una carpeta o todo el proyecto como `.zip`.
Por ahora los datos se guardan en el `localStorage` del navegador (sobreviven a una recarga); todavía no usa el backend.

React 19 + TypeScript (estricto) + Vite, con Material UI y lucide-react, como el frontend anterior.

## Cómo correrlo

Requiere Node.js 20.19+ (o 22.12+) y npm.

```bash
npm install
npm run dev      # http://localhost:5173
npm run build    # tsc + build de producción en dist/
npm run lint     # oxlint, el linter que trae la plantilla de Vite
```

La primera vez arranca con archivos de ejemplo. Para volver a ellos, borre la clave `contacto-alien.files.v1` del
`localStorage`.

## Estructura

```
src/
  main.tsx                arranque
  app/                    tema, layout (barra superior, pestaña de archivos, barra de estado) y estilos
                          App.tsx es el único lugar que elige el repositorio
  features/files/
    model/                tipos del dominio y reglas como funciones puras, sin React
    data/                 FileRepository (interfaz asíncrona) y LocalFileRepository (localStorage)
    io/                   leer archivos elegidos del disco y armar/leer .zip
    state/                FilesProvider (useReducer + contexto) y el hook useFiles
    ui/                   componentes: Explorer, TreeNode, NameRow, TreeMenu, DiskOpenMenu, MoveDialog...
    messages.ts           textos que ve el usuario
  shared/
    theme/                paleta y tema de Material UI
    ui/                   TipButton, ConfirmDialog, Toast y utilidades de vista
    browser/              descargar un archivo desde el navegador
```

## Responsabilidad de cada capa

- **model/**: qué es un archivo y una carpeta (`FileNode`, lista plana enlazada por `parentId`) y las reglas: nombre
  no vacío, sin barras ni espacios, extensión `.pig`/`.y`/`.z` en archivos, sin duplicados en la misma carpeta, y no
  mover una carpeta dentro de sí misma ni de una subcarpeta suya. Las operaciones devuelven una lista nueva o lanzan
  `FileRuleError`. No depende de React ni del almacenamiento.
- **data/**: dónde viven los datos. `FileRepository` es la única puerta; todos sus métodos devuelven `Promise`.
  `LocalFileRepository` aplica las operaciones del modelo y guarda en `localStorage`.
- **state/**: estado de la pantalla (lista de nodos, selección, carpetas abiertas, edición en línea, diálogo, aviso).
  Cada cambio llama al repositorio, vuelve a leer la lista y traduce los errores de reglas a mensajes.
- **ui/**: solo muestra y avisa qué pidió el usuario; nunca toca `localStorage` ni el repositorio directamente.

## Conexión con el backend

Cuando exista la API, se crea `features/files/data/HttpFileRepository.ts` que implemente `FileRepository` con
`fetch` (los mismos métodos: `list`, `createFile`, `createFolder`, `rename`, `move`, `remove`, `importFiles`,
`replaceAll`), y en `app/App.tsx` se cambia `new LocalFileRepository()` por `new HttpFileRepository(baseUrl)`.
El estado y la vista no cambian. El backend debe validar las mismas reglas y responder con un código de error que
se pueda convertir en `FileRuleError`.
