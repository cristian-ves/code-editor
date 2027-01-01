import { useCallback, useEffect, useMemo, useRef, useState, type ReactNode } from 'react'
import { CompileRequestError, CompilerUnavailableError, type CompilerApi } from '../data/CompilerApi'
import { MSG } from '../messages'
import { generatedCode, type CompileError, type RunTarget } from '../model/types'
import { ExecutionContext, type ExecutionActions, type ExecutionState } from './executionContext'

const initialState: ExecutionState = {
  status: 'idle',
  entry: null,
  result: null,
  execution: null,
  executedIn: 'c',
  target: 'c',
  input: '',
  live: null,
  tab: 'ast',
  toast: null,
}

/** Runs files through the compiler API, keeps the last result and the errors found while typing. */
export function ExecutionProvider({ api, children }: { api: CompilerApi; children: ReactNode }) {
  const [state, setState] = useState(initialState)
  const validation = useRef<AbortController | null>(null)
  // The run reads the input and the target when it starts, without depending on the state.
  const input = useRef(initialState.input)
  const target = useRef<RunTarget>(initialState.target)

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
      const executedIn = target.current
      setState((current) => ({ ...current, status: 'running', toast: null }))
      try {
        const result = await api.compile({ entry, files })
        // Errors are what needs attention first; a program opens on its console and a library on its tree.
        const failed = result.errors.length > 0
        const isProgram = entry.toLowerCase().endsWith('.pig')
        const tab = failed ? 'errors' : isProgram ? 'console' : 'ast'
        const runs = !failed && generatedCode(result, executedIn).code !== ''
        const live = { entry, errors: result.errors, status: 'done' as const }
        const status = runs ? 'running' : 'done'
        setState((current) => ({ ...current, status, entry, result, execution: null, executedIn, live, tab }))
        if (!runs) return
        const execution = await api.run({ entry, files, input: input.current, target: executedIn })
        setState((current) => ({ ...current, status: 'done', execution }))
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
      setInput: (text) => {
        input.current = text
        setState((current) => ({ ...current, input: text }))
      },
      setTarget: (next) => {
        target.current = next
        setState((current) => ({ ...current, target: next }))
      },
      showTab: (tab) => setState((current) => ({ ...current, tab })),
      dismissToast: () => setState((current) => ({ ...current, toast: null })),
    }),
    [run, validate],
  )

  const value = useMemo(() => ({ state, actions }), [state, actions])
  return <ExecutionContext.Provider value={value}>{children}</ExecutionContext.Provider>
}
