import { ConfirmDialog } from '../../../shared/ui/ConfirmDialog'
import { MSG } from '../messages'
import { findNode } from '../model/tree'
import { useFiles } from '../state/filesContext'
import { MoveDialog } from './MoveDialog'

/** Shows whichever dialog the state asked for: delete, move or replace the workspace. */
export function FilesDialogs() {
  const { state, actions } = useFiles()
  const { dialog, nodes } = state
  if (!dialog) return null

  const done = (action: () => Promise<void>) => () => {
    actions.closeDialog()
    void action()
  }

  if (dialog.kind === 'replace') {
    return (
      <ConfirmDialog
        title={MSG.replaceTitle}
        body={MSG.replaceBody}
        confirmLabel={MSG.replaceConfirm}
        cancelLabel={MSG.cancel}
        onClose={actions.closeDialog}
        onConfirm={done(() => actions.replaceWorkspace(dialog.picked))}
      />
    )
  }

  const node = findNode(nodes, dialog.id)
  if (!node) return null

  if (dialog.kind === 'move') {
    return (
      <MoveDialog
        nodes={nodes}
        node={node}
        onClose={actions.closeDialog}
        onMove={(targetId) => done(() => actions.move(node.id, targetId))()}
      />
    )
  }

  return (
    <ConfirmDialog
      title={MSG.deleteTitle(node.name)}
      body={MSG.deleteBody(node.kind === 'folder')}
      confirmLabel={MSG.deleteConfirm}
      cancelLabel={MSG.cancel}
      onClose={actions.closeDialog}
      onConfirm={done(() => actions.remove(node.id))}
    />
  )
}
