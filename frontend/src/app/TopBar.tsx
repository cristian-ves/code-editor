import { ChevronRight } from 'lucide-react'
import { RunButton } from '../features/execution/ui/RunButton'
import { MSG } from '../features/files/messages'
import { languageOf } from '../features/files/model/language'
import { findNode, pathOf } from '../features/files/model/tree'
import { useFiles } from '../features/files/state/filesContext'
import { SaveButtons } from '../features/files/ui/SaveButtons'
import { useRunSelected } from './useRunSelected'

/** Brand, the path of the selected file or folder, and the save and run buttons. */
export function TopBar() {
  const { state } = useFiles()
  const node = state.selectedId === null ? null : findNode(state.nodes, state.selectedId)
  const parts = node ? pathOf(state.nodes, node.id).split('/') : []
  const language = node?.kind === 'file' ? languageOf(node.name) : null
  const { fileName, run } = useRunSelected()

  return (
    <header className="appbar">
      <div className="brand">
        <span className="mark" />
        {MSG.brand}
      </div>
      {node && (
        <div className="crumb">
          {parts.slice(0, -1).map((folder, index) => (
            <span key={index} className="crumb-part">
              {folder}
              <ChevronRight size={12} strokeWidth={2.2} />
            </span>
          ))}
          <strong>{node.name}</strong>
          {language && <span className="crumb-lang">{language.label}</span>}
        </div>
      )}
      <span className="sp" />
      <SaveButtons />
      <RunButton fileName={fileName} onRun={run} />
    </header>
  )
}
