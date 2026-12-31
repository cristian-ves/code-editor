import Button from '@mui/material/Button'
import { Play } from 'lucide-react'
import { MSG } from '../messages'
import type { CompileResponse } from '../model/types'
import { useExecution } from '../state/executionContext'

/** Output of the program and the values it will read the next time it runs. */
export function ConsoleView({ result, onRun }: { result: CompileResponse; onRun: () => void }) {
  const { state, actions } = useExecution()
  const { execution, input } = state
  const running = state.status === 'running'
  if (result.errors.length > 0) return <p className="panel-empty">{MSG.noConsole}</p>
  if (!result.cCode) return <p className="panel-empty">{result.cMessage}</p>

  const ok = execution?.status === 'ok'
  const summary = running ? MSG.runningProgram : !execution ? MSG.notExecuted : ok ? MSG.finished : execution.message
  return (
    <div className="console">
      <div className="console-out" role="region" aria-label={MSG.output} aria-live="polite">
        {!running && execution?.output && <pre>{execution.output}</pre>}
        {!running && ok && !execution.output && <p className="console-note">{MSG.noOutput}</p>}
        <p className={`console-note ${running || !execution ? '' : ok ? 'ok' : 'bad'}`}>{summary}</p>
      </div>
      <div className="console-in">
        <label htmlFor="console-input">{MSG.input}</label>
        <textarea
          id="console-input"
          value={input}
          placeholder={MSG.inputHint}
          spellCheck={false}
          onChange={(event) => actions.setInput(event.target.value)}
        />
        <Button size="small" variant="outlined" disabled={running} startIcon={<Play size={14} />} onClick={onRun}>
          {MSG.runAgain}
        </Button>
      </div>
    </div>
  )
}
