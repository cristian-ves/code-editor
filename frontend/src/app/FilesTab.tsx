import { useCallback, useState } from 'react'
import type { Reveal } from '../features/editor/model/types'
import { MSG as RUN_MSG } from '../features/execution/messages'
import type { CompileError } from '../features/execution/model/types'
import { useExecution } from '../features/execution/state/executionContext'
import { ResultsPanel } from '../features/execution/ui/ResultsPanel'
import { MSG } from '../features/files/messages'
import { findByPath } from '../features/files/model/tree'
import { useFiles } from '../features/files/state/filesContext'
import { Explorer } from '../features/files/ui/Explorer'
import { FilesDialogs } from '../features/files/ui/FilesDialogs'
import { useResize } from '../shared/ui/useResize'
import { EditorPane } from './EditorPane'
import { selectedFile, workspaceFiles } from './selectedFile'

const DEFAULT_PANEL_HEIGHT = 280

/** The single tab of the app: the explorer, the editor of the selected file and, below it, the results. */
export function FilesTab() {
  const { state, actions } = useFiles()
  const execution = useExecution()
  const resize = useResize(DEFAULT_PANEL_HEIGHT)
  const selected = selectedFile(state)
  const [reveal, setReveal] = useState<Reveal | null>(null)
  const onRevealed = useCallback(() => setReveal(null), [])

  // A click on an error opens its file, if another one is selected, and puts the cursor on it.
  const jumpTo = (error: CompileError) => {
    const path = error.file || execution.state.live?.entry
    if (path && path !== selected?.path) {
      const node = findByPath(state.nodes, path)
      if (node?.kind !== 'file') {
        actions.notify(RUN_MSG.fileMissing(path), 'error')
        return
      }
      actions.select(node.id)
    }
    setReveal({ line: error.line, column: error.column, nonce: Date.now() })
  }

  // The console runs again the file it belongs to, even if another one is selected now.
  const runAgain = () => {
    const { entry, status } = execution.state
    if (entry !== null && status !== 'running') void execution.actions.run(entry, workspaceFiles(state))
  }

  return (
    <div className="main">
      <Explorer />
      <div className="center" style={{ gridTemplateRows: `minmax(0, 1fr) 7px ${resize.height}px` }}>
        {selected ? (
          <EditorPane selected={selected} reveal={reveal} onRevealed={onRevealed} />
        ) : (
          <div className="center-empty">
            <p>{MSG.emptyCenter}</p>
          </div>
        )}
        <div
          className="split"
          role="separator"
          aria-orientation="horizontal"
          aria-label={RUN_MSG.resizePanel}
          tabIndex={0}
          {...resize.handlers}
        />
        <ResultsPanel onJump={jumpTo} onRun={runAgain} />
      </div>
      <FilesDialogs />
    </div>
  )
}
