import { useFiles } from '../features/files/state/filesContext'
import { Toast } from '../shared/ui/Toast'
import { FilesTab } from './FilesTab'
import { StatusBar } from './StatusBar'
import { TopBar } from './TopBar'

/** Page layout: top bar, the file manager tab and the status bar. */
export function AppShell() {
  const { state, actions } = useFiles()
  return (
    <div className="shell" aria-busy={state.status === 'loading'}>
      <TopBar />
      <FilesTab />
      <StatusBar />
      <Toast toast={state.toast} onClose={actions.dismissToast} />
    </div>
  )
}
