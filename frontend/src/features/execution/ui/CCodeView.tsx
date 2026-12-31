import Button from '@mui/material/Button'
import { Download } from 'lucide-react'
import { downloadText } from '../../../shared/browser/download'
import { MSG } from '../messages'
import type { CompileResponse } from '../model/types'
import { useExecution } from '../state/executionContext'
import { CodeView } from './CodeView'

/** escuela/main.pig → main.c */
function cFileName(entry: string): string {
  return entry.slice(entry.lastIndexOf('/') + 1).replace(/\.[^.]*$/, '') + '.c'
}

/** The generated .c file and the button that downloads it. */
export function CCodeView({ result }: { result: CompileResponse }) {
  const { state } = useExecution()
  if (result.errors.length > 0) return <p className="panel-empty">{MSG.noCode}</p>
  if (!result.cCode) return <p className="panel-empty">{result.cMessage}</p>
  return (
    <div className="c-view">
      <div className="c-bar">
        <Button
          size="small"
          startIcon={<Download size={15} />}
          onClick={() => downloadText(cFileName(state.entry ?? 'programa'), result.cCode)}
        >
          {MSG.downloadC}
        </Button>
      </div>
      <div className="c-code">
        <CodeView code={result.cCode} label={MSG.tabs.c} />
      </div>
    </div>
  )
}
