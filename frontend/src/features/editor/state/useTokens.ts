import { useEffect, useRef, useState } from 'react'
import type { SourceToken } from '../model/types'
import { useEditorApi } from './editorApiContext'

/** Pause after the last change before asking again; a newly opened file is asked at once. */
const DELAY_MS = 200

interface TokensState {
  readonly path: string | null
  readonly tokens: readonly SourceToken[]
  readonly failed: boolean
}

const EMPTY: readonly SourceToken[] = []

/**
 * Colors of a file, from the server. Each change cancels the request still on its way. The answer is kept with the
 * path it belongs to, so the colors of one file are never painted over another.
 */
export function useTokens(path: string | null, content: string): { tokens: readonly SourceToken[]; failed: boolean } {
  const api = useEditorApi()
  const [state, setState] = useState<TokensState>({ path: null, tokens: EMPTY, failed: false })
  const lastPath = useRef<string | null>(null)

  useEffect(() => {
    if (path === null) return undefined
    const controller = new AbortController()
    const delay = lastPath.current === path ? DELAY_MS : 0
    lastPath.current = path
    const timer = setTimeout(() => {
      api
        .tokenize({ path, content }, controller.signal)
        .then((tokens) => {
          if (!controller.signal.aborted) setState({ path, tokens, failed: false })
        })
        .catch(() => {
          if (controller.signal.aborted) return
          setState((previous) => ({ path, tokens: previous.path === path ? previous.tokens : EMPTY, failed: true }))
        })
    }, delay)
    return () => {
      clearTimeout(timer)
      controller.abort()
    }
  }, [api, path, content])

  return state.path === path ? state : { tokens: EMPTY, failed: false }
}
