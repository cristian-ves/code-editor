import CssBaseline from '@mui/material/CssBaseline'
import { ThemeProvider } from '@mui/material/styles'
import { LocalFileRepository } from '../features/files/data/LocalFileRepository'
import { FilesProvider } from '../features/files/state/FilesProvider'
import { GlobalVars } from '../shared/theme/GlobalVars'
import { theme } from '../shared/theme/theme'
import { AppShell } from './AppShell'

// The only place that chooses the storage. To use the backend, pass an HttpFileRepository here instead.
const repository = new LocalFileRepository()

export function App() {
  return (
    <ThemeProvider theme={theme}>
      <CssBaseline />
      <GlobalVars />
      <FilesProvider repository={repository}>
        <AppShell />
      </FilesProvider>
    </ThemeProvider>
  )
}
