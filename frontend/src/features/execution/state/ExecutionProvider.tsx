import { useCallback, useEffect, useMemo, useRef, useState, type ReactNode } from 'react'
import { CompileRequestError, CompilerUnavailableError, type CompilerApi } from '../data/CompilerApi'
import { MSG } from '../messages'
import type { CompileError } from '../model/types'
import { ExecutionContext, type ExecutionActions, type ExecutionState } from './executionContext'

const initialState: ExecutionState = { status: 'idle', entry: null, result: null, live: null, tab: 'ast', toast: null }

/** Runs files through the compiler API, keeps the last result and the errors found while typing. */
export function ExecutionProvider({ api, children }: { api: CompilerApi; children: ReactNode }) {
  const [state, setState] = useState(initialState)
  const validation = useRef<AbortController | null>(null)

  useEffect(() => () => validation.current?.abort(), [])

  const fail = useCallback((message: string) => {
    setState((current) => ({
      ...current,
      status: current.result ? 'done' : 'idle',
      toast: { id: Date.now(), message, tone: 'error' },
    }))
  }, [])

  const run = useCallback<ExecutionActions['run']>(
    async (entry, files) => {
      setState((current) => ({ ...current, status: 'running', toast: null }))
      try {
        const result = await api.compile({ entry, files })
        // Errors are what needs attention first; a clean run opens on the tree.
        const tab = result.errors.length > 0 ? 'errors' : 'ast'
        const live = { entry, errors: result.errors, status: 'done' as const }
        setState((current) => ({ ...current, status: 'done', entry, result, live, tab }))
      } catch (error) {
        if (error instanceof CompileRequestError) fail(error.message)
        else if (error instanceof CompilerUnavailableError) fail(MSG.serverDown)
        else {
          console.error('Run failed', error)
          fail(MSG.unexpected)
        }
      }
    },
    [api, fail],
  )

  const validate = useCallback<ExecutionActions['validate']>(
    async (entry, files) => {
      validation.current?.abort()
      const controller = new AbortController()
      validation.current = controller
      // The previous errors of the same file stay on screen until the answer arrives.
      const previous = (current: ExecutionState): readonly CompileError[] =>
        current.live?.entry === entry ? current.live.errors : []
      setState((current) => ({ ...current, live: { entry, errors: previous(current), status: 'checking' } }))
      try {
        const { errors } = await api.diagnostics({ entry, files }, controller.signal)
        if (controller.signal.aborted) return
        setState((current) => ({ ...current, live: { entry, errors, status: 'done' } }))
      } catch (error) {
        if (controller.signal.aborted) return
        if (!(error instanceof CompilerUnavailableError || error instanceof CompileRequestError)) {
          console.error('Validation failed', error)
        }
        setState((current) => ({ ...current, live: { entry, errors: previous(current), status: 'failed' } }))
      }
    },
    [api],
  )

  const actions = useMemo<ExecutionActions>(
    () => ({
      run,
      validate,
      showTab: (tab) => setState((current) => ({ ...current, tab })),
      dismissToast: () => setState((current) => ({ ...current, toast: null })),
    }),
    [run, validate],
  )

  const value = useMemo(() => ({ state, actions }), [state, actions])
  return <ExecutionContext.Provider value={value}>{children}</ExecutionContext.Provider>
}
