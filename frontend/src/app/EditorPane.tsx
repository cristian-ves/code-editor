import { useMemo } from 'react'
import { MSG } from '../features/editor/messages'
import type { Reveal } from '../features/editor/model/types'
import { useTokens } from '../features/editor/state/useTokens'
import { CodeEditor } from '../features/editor/ui/CodeEditor'
import { errorsOf, useExecution } from '../features/execution/state/executionContext'
import { useFiles } from '../features/files/state/filesContext'
import { FileBadge } from '../features/files/ui/FileBadge'
import type { SelectedFile } from './selectedFile'

interface EditorPaneProps {
  selected: SelectedFile
  reveal: Reveal | null
  onRevealed: () => void
}

/** The tab of the selected file and its editor. What is typed becomes a draft until Ctrl+S saves it. */
export function EditorPane({ selected, reveal, onRevealed }: EditorPaneProps) {
  const { actions } = useFiles()
  const execution = useExecution()
  // The textarea works with "\n" only; files opened from disk may use "\r\n".
  const content = useMemo(() => selected.content.replace(/\r\n?/g, '\n'), [selected.content])
  const { tokens, failed } = useTokens(selected.path, content)
  const errors = useMemo(() => errorsOf(execution.state, selected.path), [execution.state, selected.path])
  const { id, name } = selected.file

  return (
    <div className="viewer">
      <div className="tabs-row">
        <div className="tab active" title={selected.path}>
          <FileBadge name={name} />
          {name}
          {selected.dirty && <span className="dirty" role="img" aria-label={MSG.unsaved} title={MSG.unsaved} />}
        </div>
      </div>
      <div className="editor-wrap">
        <CodeEditor
          key={id}
          label={name}
          value={content}
          language={selected.language}
          tokens={tokens}
          errors={errors}
          reveal={reveal}
          onRevealed={onRevealed}
          onChange={(text) => actions.setDraft(id, text)}
        />
        {failed && <div className="floating-note">{MSG.highlightUnavailable}</div>}
      </div>
    </div>
  )
}
