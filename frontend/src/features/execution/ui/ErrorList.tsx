import { Check } from 'lucide-react'
import { MSG } from '../messages'
import type { CompileError } from '../model/types'
import { PhaseLabel } from './PhaseLabel'

/** The errors of a file and of the files it imports, which show their path; a click puts the editor's cursor on the error. */
export function ErrorList({ errors, onJump }: { errors: readonly CompileError[]; onJump: (error: CompileError) => void }) {
  if (errors.length === 0) {
    return (
      <p className="panel-empty ok">
        <Check size={16} strokeWidth={2} />
        {MSG.noErrors}
      </p>
    )
  }
  return (
    <ul className="errs" aria-label={MSG.tabs.errors}>
      {errors.map((error, index) => (
        <li key={index}>
          <button type="button" className="er" title={MSG.jumpTip} onClick={() => onJump(error)}>
            <PhaseLabel phase={error.phase} />
            <span>{error.message}</span>
            <span className="loc">
              {error.file && <span className="file">{error.file}</span>}
              {MSG.location(error.line, error.column)}
            </span>
          </button>
        </li>
      ))}
    </ul>
  )
}
