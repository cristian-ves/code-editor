import Button from '@mui/material/Button'
import ToggleButton from '@mui/material/ToggleButton'
import ToggleButtonGroup from '@mui/material/ToggleButtonGroup'
import { Play } from 'lucide-react'
import { MSG } from '../messages'
import { generatedCode, TARGETS, type CompileResponse, type RunTarget } from '../model/types'
import { useExecution } from '../state/executionContext'

const TARGET_IDS = Object.keys(TARGETS) as RunTarget[]

/** Output of the program, and what the next run will execute and read. */
export function ConsoleView({ result, onRun }: { result: CompileResponse; onRun: () => void }) {
  const { state, actions } = useExecution()
  const { execution, executedIn, target, input } = state
  const running = state.status === 'running'
  if (result.errors.length > 0) return <p className="panel-empty">{MSG.noConsole}</p>
  // Only a library has no code for any target; if one of them fails, the other can still be chosen.
  if (TARGET_IDS.every((id) => !generatedCode(result, id).code)) return <p className="panel-empty">{result.cMessage}</p>

  const ok = execution?.status === 'ok'
  const ran = TARGETS[executedIn].label
  const summary = running
    ? MSG.runningProgram(ran)
    : !execution
      ? generatedCode(result, executedIn).message || MSG.notExecuted
      : ok
        ? MSG.finished(ran)
        : execution.message
  return (
    <div className="console">
      <div className="console-out" role="region" aria-label={MSG.output} aria-live="polite">
        {!running && execution?.output && <pre>{execution.output}</pre>}
        {!running && ok && !execution.output && <p className="console-note">{MSG.noOutput}</p>}
        <p className={`console-note ${running || !execution ? '' : ok ? 'ok' : 'bad'}`}>{summary}</p>
      </div>
      <div className="console-in">
        <div className="console-target">
          <span id="console-target">{MSG.target}</span>
          <ToggleButtonGroup
            exclusive
            size="small"
            value={target}
            aria-labelledby="console-target"
            onChange={(_event, next: RunTarget | null) => {
              if (next) actions.setTarget(next)
            }}
          >
            {TARGET_IDS.map((id) => (
              <ToggleButton key={id} value={id}>
                {TARGETS[id].label}
              </ToggleButton>
            ))}
          </ToggleButtonGroup>
        </div>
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
