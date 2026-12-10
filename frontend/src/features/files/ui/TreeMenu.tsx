import Divider from '@mui/material/Divider'
import Menu from '@mui/material/Menu'
import MenuItem from '@mui/material/MenuItem'
import { MSG } from '../messages'

export interface TreeMenuProps {
  position: { top: number; left: number } | null
  /** True when the menu is over a file or folder; false for the empty area (workspace root). */
  onNode: boolean
  onClose: () => void
  onNewFile: () => void
  onNewFolder: () => void
  onRename: () => void
  onMove: () => void
  onDownload: () => void
  onDelete: () => void
}

/** Context menu of the explorer. */
export function TreeMenu({ position, onNode, onClose, onNewFile, onNewFolder, onRename, onMove, onDownload, onDelete }: TreeMenuProps) {
  const run = (action: () => void) => () => {
    onClose()
    action()
  }
  return (
    <Menu
      open={position !== null}
      onClose={onClose}
      // The inline name field takes focus right after the menu closes; restoring focus would blur it and cancel.
      disableRestoreFocus
      anchorReference="anchorPosition"
      anchorPosition={position ?? undefined}
    >
      <MenuItem onClick={run(onNewFile)}>{MSG.menu.newFile}</MenuItem>
      <MenuItem onClick={run(onNewFolder)}>{MSG.menu.newFolder}</MenuItem>
      {onNode && (
        <MenuItem onClick={run(onRename)}>
          {MSG.menu.rename}
          <small className="hint">F2</small>
        </MenuItem>
      )}
      {onNode && <MenuItem onClick={run(onMove)}>{MSG.menu.move}</MenuItem>}
      <MenuItem onClick={run(onDownload)}>{onNode ? MSG.menu.download : MSG.menu.downloadProject}</MenuItem>
      {onNode && <Divider sx={{ my: 0.5 }} />}
      {onNode && (
        <MenuItem onClick={run(onDelete)} sx={{ color: 'error.main' }}>
          {MSG.menu.delete}
          <small className="hint">Supr</small>
        </MenuItem>
      )}
    </Menu>
  )
}
