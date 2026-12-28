import { MSG as RUN_MSG } from '../features/execution/messages'
import { useExecution } from '../features/execution/state/executionContext'
import { MSG } from '../features/files/messages'
import { countFiles } from '../features/files/model/tree'
import { useFiles } from '../features/files/state/filesContext'

export function StatusBar() {
  const { state } = useFiles()
  const { live } = useExecution().state
  const unsaved = Object.keys(state.drafts).length
  return (
    <footer className="status">
      <span>{MSG.fileCount(countFiles(state.nodes))}</span>
      {live && (
        <span className={live.status === 'failed' ? 'bad-text' : ''}>{RUN_MSG.validation(live.status, live.errors.length)}</span>
      )}
      <span className="sp" />
      {state.status === 'failed' ? (
        <span className="bad-text">{MSG.loadFailed}</span>
      ) : unsaved > 0 ? (
        <span className="warn-text">{MSG.unsavedCount(unsaved)}</span>
      ) : (
        <span>{state.status === 'loading' ? MSG.loading : MSG.savedBrowser}</span>
      )}
    </footer>
  )
}
