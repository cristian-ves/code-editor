import Button from '@mui/material/Button'
import Tooltip from '@mui/material/Tooltip'
import { Save, SaveAll } from 'lucide-react'
import { MSG } from '../messages'
import { useFiles } from '../state/filesContext'

/** Saves the selected file, or every file with unsaved changes. Each button is active only when it has work to do. */
export function SaveButtons() {
  const { state, actions } = useFiles()
  const { selectedId, drafts } = state
  const unsaved = Object.keys(drafts).length
  const canSave = selectedId !== null && drafts[selectedId] !== undefined
  return (
    <div className="save-buttons">
      <Tooltip title={canSave ? MSG.saveTip : MSG.nothingToSave} placement="bottom">
        <span>
          <Button
            variant="outlined"
            disabled={!canSave}
            startIcon={<Save size={15} />}
            onClick={() => {
              if (selectedId !== null) void actions.saveFile(selectedId)
            }}
          >
            {MSG.save}
          </Button>
        </span>
      </Tooltip>
      <Tooltip title={unsaved > 0 ? MSG.saveAllTip(unsaved) : MSG.nothingToSaveAll} placement="bottom">
        <span>
          <Button
            variant="outlined"
            disabled={unsaved === 0}
            startIcon={<SaveAll size={15} />}
            onClick={() => void actions.saveAll()}
          >
            {MSG.saveAll}
          </Button>
        </span>
      </Tooltip>
    </div>
  )
}
