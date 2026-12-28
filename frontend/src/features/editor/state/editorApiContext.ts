import { createContext, useContext } from 'react'
import type { EditorApi } from '../data/EditorApi'

export const EditorApiContext = createContext<EditorApi | null>(null)

export function useEditorApi(): EditorApi {
  const api = useContext(EditorApiContext)
  if (!api) throw new Error('useEditorApi must be used inside <EditorApiContext.Provider>')
  return api
}
