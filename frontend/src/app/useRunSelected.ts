import { useExecution } from '../features/execution/state/executionContext'
import { useFiles } from '../features/files/state/filesContext'
import { selectedFile, workspaceFiles } from './selectedFile'

/**
 * The run action of the top bar and of Ctrl+Enter. It sends the selected file as it is in the editor, with every
 * other file of the workspace (drafts included) so that Pig imports can be resolved.
 */
export function useRunSelected(): { fileName: string | null; run: () => void } {
  const { state } = useFiles()
  const execution = useExecution()
  const selected = selectedFile(state)
  const runnable = selected?.language ? selected : null
  return {
    fileName: runnable?.file.name ?? null,
    run: () => {
      if (runnable && execution.state.status !== 'running') {
        void execution.actions.run(runnable.path, workspaceFiles(state))
      }
    },
  }
}
