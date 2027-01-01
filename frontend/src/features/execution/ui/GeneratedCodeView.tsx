import Button from '@mui/material/Button'
import { Download } from 'lucide-react'
import { downloadText } from '../../../shared/browser/download'
import { MSG } from '../messages'
import { generatedCode, TARGETS, type CompileResponse, type RunTarget } from '../model/types'
import { useExecution } from '../state/executionContext'
import { CodeView } from './CodeView'

/** escuela/main.pig → main.c */
function codeFileName(entry: string, extension: string): string {
  return entry.slice(entry.lastIndexOf('/') + 1).replace(/\.[^.]*$/, '') + extension
}

/** The code generated for one target and the button that downloads it. */
export function GeneratedCodeView({ result, target }: { result: CompileResponse; target: RunTarget }) {
  const { state } = useExecution()
  const { label, extension } = TARGETS[target]
  const { code, message } = generatedCode(result, target)
  if (result.errors.length > 0) return <p className="panel-empty">{MSG.noCode(label)}</p>
  if (!code) return <p className="panel-empty">{message}</p>
  return (
    <div className="c-view">
      <div className="c-bar">
        <Button
          size="small"
          startIcon={<Download size={15} />}
          onClick={() => downloadText(codeFileName(state.entry ?? 'programa', extension), code)}
        >
          {MSG.downloadCode(extension)}
        </Button>
      </div>
      <div className="c-code">
        <CodeView code={code} label={MSG.tabs[target]} />
      </div>
    </div>
  )
}
