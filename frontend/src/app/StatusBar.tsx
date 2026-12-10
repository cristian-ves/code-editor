import { MSG } from '../features/files/messages'
import { countFiles } from '../features/files/model/tree'
import { useFiles } from '../features/files/state/filesContext'

export function StatusBar() {
  const { state } = useFiles()
  return (
    <footer className="status">
      <span>{MSG.fileCount(countFiles(state.nodes))}</span>
      <span className="sp" />
      {state.status === 'failed' ? (
        <span className="bad-text">{MSG.loadFailed}</span>
      ) : (
        <span>{state.status === 'loading' ? MSG.loading : MSG.savedBrowser}</span>
      )}
    </footer>
  )
}
