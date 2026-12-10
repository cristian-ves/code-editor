import { useEffect, useRef, useState, type KeyboardEvent } from 'react'
import { ChevronRight, Folder } from 'lucide-react'
import { indent } from '../../../shared/ui/indent'
import { NO_AUTOFILL } from '../../../shared/ui/noAutofill'
import { MSG } from '../messages'
import type { NameError } from '../model/rules'
import type { NodeKind } from '../model/types'
import { FileBadge } from './FileBadge'

interface NameRowProps {
  depth: number
  initial?: string
  kind: NodeKind
  validate: (name: string) => NameError | null
  onCommit: (name: string) => void
  onCancel: () => void
}

/**
 * A tree row with a text field, used to create and to rename. Enter or losing focus confirms a valid name, Escape
 * cancels, and an empty name cancels on blur. The reason for an invalid name shows under the row.
 */
export function NameRow({ depth, initial = '', kind, validate, onCommit, onCancel }: NameRowProps) {
  const [name, setName] = useState(initial)
  const [touched, setTouched] = useState(false)
  const ref = useRef<HTMLInputElement>(null)
  const finished = useRef(false)
  const error = validate(name)
  const isFile = kind === 'file'

  // Focus on mount; a rename selects the base name so typing replaces it and keeps the extension.
  useEffect(() => {
    const input = ref.current
    if (!input) return
    input.focus()
    const dot = initial.lastIndexOf('.')
    input.setSelectionRange(0, isFile && dot > 0 ? dot : initial.length)
  }, [initial, isFile])

  // The row unmounts right after a commit and fires blur once more: only the first outcome counts.
  function finish(action: () => void) {
    if (finished.current) return
    finished.current = true
    action()
  }

  function onKeyDown(event: KeyboardEvent<HTMLInputElement>) {
    if (event.nativeEvent.isComposing) return
    if (event.key === 'Enter') {
      event.preventDefault()
      if (!name.trim()) finish(onCancel)
      else if (error) setTouched(true)
      else finish(() => onCommit(name.trim()))
    } else if (event.key === 'Escape') {
      event.preventDefault()
      event.stopPropagation()
      finish(onCancel)
    }
  }

  function onBlur() {
    if (!name.trim() || error) finish(onCancel)
    else finish(() => onCommit(name.trim()))
  }

  const showError = touched && error !== null

  return (
    <li role="none">
      <div className={`row editing${showError ? ' invalid' : ''}`} style={indent(depth)}>
        {isFile ? (
          <>
            <span className="gap" />
            <FileBadge name={name} />
          </>
        ) : (
          <>
            <ChevronRight className="chev" size={12} strokeWidth={2.2} />
            <Folder className="fold" size={16} strokeWidth={1.8} />
          </>
        )}
        <input
          ref={ref}
          className="name-input"
          value={name}
          aria-label={isFile ? MSG.fileNameLabel : MSG.folderNameLabel}
          aria-invalid={showError}
          aria-describedby={showError ? 'name-row-error' : undefined}
          onChange={(event) => {
            setName(event.target.value)
            setTouched(true)
          }}
          onKeyDown={onKeyDown}
          onBlur={onBlur}
          {...NO_AUTOFILL}
        />
      </div>
      {showError && (
        <div id="name-row-error" className="name-error" role="alert" style={indent(depth)}>
          {MSG.rules[error]}
        </div>
      )}
    </li>
  )
}
