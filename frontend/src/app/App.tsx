import CssBaseline from '@mui/material/CssBaseline'
import { ThemeProvider } from '@mui/material/styles'
import { HttpEditorApi } from '../features/editor/data/HttpEditorApi'
import { EditorApiContext } from '../features/editor/state/editorApiContext'
import { HttpCompilerApi } from '../features/execution/data/HttpCompilerApi'
import { ExecutionProvider } from '../features/execution/state/ExecutionProvider'
import { LocalFileRepository } from '../features/files/data/LocalFileRepository'
import { FilesProvider } from '../features/files/state/FilesProvider'
import { GlobalVars } from '../shared/theme/GlobalVars'
import { theme } from '../shared/theme/theme'
import { AppShell } from './AppShell'

// The only place that chooses the storage. To use the backend, pass an HttpFileRepository here instead.
const repository = new LocalFileRepository()
const compilerApi = new HttpCompilerApi()
const editorApi = new HttpEditorApi()

export function App() {
  return (
    <ThemeProvider theme={theme}>
      <CssBaseline />
      <GlobalVars />
      <FilesProvider repository={repository}>
        <ExecutionProvider api={compilerApi}>
          <EditorApiContext.Provider value={editorApi}>
            <AppShell />
          </EditorApiContext.Provider>
        </ExecutionProvider>
      </FilesProvider>
    </ThemeProvider>
  )
}
