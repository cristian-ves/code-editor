import { useEffect, useMemo } from 'react'
import { useExecution } from '../features/execution/state/executionContext'
import { useFiles } from '../features/files/state/filesContext'
import { selectedFile, workspaceFiles } from './selectedFile'

/** Pause after the last change before the selected file is validated. */
const DELAY_MS = 600

/**
 * Validates the selected file 600 ms after the last change to it or to any other file of the workspace (another
 * file may be imported). Only the errors come back; the tree and the tables change only with Ejecutar.
 */
export function useLiveValidation() {
  const { state } = useFiles()
  const { actions } = useExecution()
  const selected = selectedFile(state)
  const entry = selected?.language ? selected.path : null
  const { nodes, drafts } = state
  const files = useMemo(() => workspaceFiles({ nodes, drafts }), [nodes, drafts])

  useEffect(() => {
    if (entry === null) return undefined
    const timer = setTimeout(() => void actions.validate(entry, files), DELAY_MS)
    return () => clearTimeout(timer)
  }, [entry, files, actions])
}
