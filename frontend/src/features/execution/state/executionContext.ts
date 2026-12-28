import { createContext, useContext } from 'react'
import type { ToastData } from '../../../shared/ui/Toast'
import type { CompileError, CompileResponse, LiveErrors, ResultTab, SourceFile } from '../model/types'

export interface ExecutionState {
  readonly status: 'idle' | 'running' | 'done'
  /** Path of the file the result belongs to. */
  readonly entry: string | null
  readonly result: CompileResponse | null
  /** The newest errors known: those of the last run, replaced by each validation while typing. */
  readonly live: LiveErrors | null
  readonly tab: ResultTab
  readonly toast: ToastData | null
}

export interface ExecutionActions {
  /** Compiles entry and shows the tree, the tables and the errors. */
  run(entry: string, files: readonly SourceFile[]): Promise<void>
  /** Asks only for the errors of entry; a newer call cancels the one still on its way. */
  validate(entry: string, files: readonly SourceFile[]): Promise<void>
  showTab(tab: ResultTab): void
  dismissToast(): void
}

export interface ExecutionContextValue {
  readonly state: ExecutionState
  readonly actions: ExecutionActions
}

export const ExecutionContext = createContext<ExecutionContextValue | null>(null)

export function useExecution(): ExecutionContextValue {
  const value = useContext(ExecutionContext)
  if (!value) throw new Error('useExecution must be used inside <ExecutionProvider>')
  return value
}

const NO_ERRORS: readonly CompileError[] = []

/** Errors inside entry itself (not in its imports), or none when the newest errors belong to another file. */
export function errorsOf(state: ExecutionState, entry: string | null): readonly CompileError[] {
  return entry !== null && state.live?.entry === entry ? state.live.errors.filter((error) => !error.file) : NO_ERRORS
}
