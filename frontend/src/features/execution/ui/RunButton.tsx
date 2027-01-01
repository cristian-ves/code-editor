import Button from '@mui/material/Button'
import Tooltip from '@mui/material/Tooltip'
import { Play } from 'lucide-react'
import { MSG } from '../messages'
import { TARGETS } from '../model/types'
import { useExecution } from '../state/executionContext'

/** Main action of the top bar. fileName is the runnable file that is selected, or null when there is none. */
export function RunButton({ fileName, onRun }: { fileName: string | null; onRun: () => void }) {
  const { state } = useExecution()
  const running = state.status === 'running'
  return (
    <Tooltip title={fileName ? MSG.runTip(fileName, TARGETS[state.target].label) : MSG.runDisabled} placement="bottom">
      <span>
        <Button
          variant="contained"
          color="primary"
          className={running ? 'busy' : ''}
          disabled={!fileName}
          aria-busy={running}
          startIcon={running ? <span className="spinner" aria-hidden="true" /> : <Play size={16} fill="currentColor" />}
          onClick={onRun}
        >
          {running ? MSG.running : MSG.run}
        </Button>
      </span>
    </Tooltip>
  )
}
