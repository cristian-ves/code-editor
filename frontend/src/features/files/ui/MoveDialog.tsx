import { Folder } from 'lucide-react'
import { useState } from 'react'
import { ConfirmDialog } from '../../../shared/ui/ConfirmDialog'
import { indent } from '../../../shared/ui/indent'
import { MSG } from '../messages'
import { validateMove } from '../model/rules'
import { childrenOf } from '../model/tree'
import type { FileNode, NodeId } from '../model/types'

interface MoveDialogProps {
  nodes: readonly FileNode[]
  node: FileNode
  onMove: (targetId: NodeId | null) => void
  onClose: () => void
}

/** Lists every folder as a destination; the ones that break a rule are shown disabled with the reason. */
export function MoveDialog({ nodes, node, onMove, onClose }: MoveDialogProps) {
  const [target, setTarget] = useState<NodeId | null | undefined>(undefined)

  const options: { id: NodeId | null; name: string; depth: number }[] = [{ id: null, name: MSG.workspaceRoot, depth: 0 }]
  const walk = (parentId: NodeId | null, depth: number): void => {
    for (const child of childrenOf(nodes, parentId)) {
      if (child.kind !== 'folder') continue
      options.push({ id: child.id, name: child.name, depth })
      walk(child.id, depth + 1)
    }
  }
  walk(null, 1)

  return (
    <ConfirmDialog
      title={MSG.moveTitle(node.name)}
      confirmLabel={MSG.moveConfirm}
      cancelLabel={MSG.cancel}
      destructive={false}
      confirmDisabled={target === undefined || target === node.parentId}
      onClose={onClose}
      onConfirm={() => target !== undefined && onMove(target)}
      body={
        <>
          {MSG.moveBody}
          <ul className="folder-list" role="listbox" aria-label={MSG.moveBody}>
            {options.map((option) => {
              const error = option.id === node.parentId ? null : validateMove(nodes, node.id, option.id)
              const selected = option.id === target
              return (
                <li key={option.id ?? 'root'} role="none">
                  <button
                    type="button"
                    role="option"
                    aria-selected={selected}
                    className={`row${selected ? ' selected' : ''}`}
                    style={indent(option.depth)}
                    disabled={error !== null}
                    title={error ? MSG.rules[error] : undefined}
                    onClick={() => setTarget(option.id)}
                  >
                    <Folder className="fold" size={16} strokeWidth={1.8} />
                    <span className="name">{option.name}</span>
                  </button>
                </li>
              )
            })}
          </ul>
        </>
      }
    />
  )
}
