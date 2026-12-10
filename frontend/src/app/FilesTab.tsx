import { MSG } from '../features/files/messages'
import { Explorer } from '../features/files/ui/Explorer'
import { FilesDialogs } from '../features/files/ui/FilesDialogs'

/** The single tab of the app: the explorer on the left. The right side is reserved for the editor. */
export function FilesTab() {
  return (
    <div className="main">
      <Explorer />
      <div className="center center-empty">
        <p>{MSG.emptyCenter}</p>
      </div>
      <FilesDialogs />
    </div>
  )
}
