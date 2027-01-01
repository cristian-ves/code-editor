import { useEffect } from 'react'
import { useExecution } from '../features/execution/state/executionContext'
import { useFiles } from '../features/files/state/filesContext'
import { Toast } from '../shared/ui/Toast'
import { useShortcuts } from '../shared/ui/useShortcuts'
import { FilesTab } from './FilesTab'
import { StatusBar } from './StatusBar'
import { TopBar } from './TopBar'
import { useLiveValidation } from './useLiveValidation'
import { useRunSelected } from './useRunSelected'

/** Page layout: top bar, the workspace tab and the status bar; also the global shortcuts. */
export function AppShell() {
  const { state, actions } = useFiles()
  const execution = useExecution()
  const { run } = useRunSelected()
  const hasDrafts = Object.keys(state.drafts).length > 0

  useLiveValidation()
  useShortcuts({
    onRun: run,
    onSave: () => {
      if (state.selectedId !== null) void actions.saveFile(state.selectedId)
    },
    onSaveAll: () => void actions.saveAll(),
  })

  // Leaving the page with unsaved drafts asks first; the browser shows its own message.
  useEffect(() => {
    if (!hasDrafts) return undefined
    const warn = (event: BeforeUnloadEvent) => event.preventDefault()
    window.addEventListener('beforeunload', warn)
    return () => window.removeEventListener('beforeunload', warn)
  }, [hasDrafts])

  return (
    <div className="shell" aria-busy={state.status === 'loading'}>
      <TopBar />
      <FilesTab />
      <StatusBar />
      <Toast toast={state.toast} onClose={actions.dismissToast} />
      <Toast toast={execution.state.toast} onClose={execution.actions.dismissToast} />
    </div>
  )
}
