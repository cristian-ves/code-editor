import Collapse from '@mui/material/Collapse'
import { ChevronRight, Folder } from 'lucide-react'
import type { MouseEvent, ReactNode } from 'react'
import { indent } from '../../../shared/ui/indent'
import { childrenOf } from '../model/tree'
import type { FileNode, NodeId } from '../model/types'
import { useFiles } from '../state/filesContext'
import { FileBadge } from './FileBadge'

export interface TreeNodeProps {
  node: FileNode
  depth: number
  tabStop: NodeId | null
  /** The inline name row to show inside folderId (create) or in place of a node (rename), or null. */
  nameRowFor: (target: { parentId: NodeId | null } | { id: NodeId }, depth: number) => ReactNode
  onContext: (event: MouseEvent, node: FileNode) => void
}

/** One row of the tree; a folder also renders its children when it is open. */
export function TreeNode({ node, depth, tabStop, nameRowFor, onContext }: TreeNodeProps) {
  const { state, actions } = useFiles()
  const renaming = nameRowFor({ id: node.id }, depth)
  if (renaming) return renaming

  const isFolder = node.kind === 'folder'
  const isOpen = isFolder && Boolean(state.expanded[node.id])
  const isSelected = node.id === state.selectedId

  return (
    <li role="none">
      <button
        type="button"
        className={`row ${node.kind}${isSelected && isFolder ? ' selected' : ''}`}
        role="treeitem"
        data-id={node.id}
        style={indent(depth)}
        aria-level={depth + 1}
        aria-expanded={isFolder ? isOpen : undefined}
        aria-current={isSelected && !isFolder ? 'true' : undefined}
        tabIndex={node.id === tabStop ? 0 : -1}
        onClick={() => {
          actions.select(node.id)
          if (isFolder) actions.toggle(node.id)
        }}
        onContextMenu={(event) => onContext(event, node)}
      >
        {isFolder ? (
          <>
            <ChevronRight className="chev" size={12} strokeWidth={2.2} />
            <Folder className="fold" size={16} strokeWidth={1.8} />
          </>
        ) : (
          <>
            <span className="gap" />
            <FileBadge name={node.name} />
          </>
        )}
        <span className="name">{node.name}</span>
      </button>
      {isFolder && (
        <Collapse in={isOpen} timeout={150} unmountOnExit>
          <ul role="group">
            {nameRowFor({ parentId: node.id }, depth + 1)}
            {childrenOf(state.nodes, node.id).map((child) => (
              <TreeNode
                key={child.id}
                node={child}
                depth={depth + 1}
                tabStop={tabStop}
                nameRowFor={nameRowFor}
                onContext={onContext}
              />
            ))}
          </ul>
        </Collapse>
      )}
    </li>
  )
}
