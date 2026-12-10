import { childrenOf } from '../model/tree'
import type { FileNode, NodeId } from '../model/types'

export interface VisibleRow {
  readonly id: NodeId
  readonly parentId: NodeId | null
  readonly kind: FileNode['kind']
  readonly depth: number
}

/** Flat, ordered list of the rows on screen (closed folders hide their content), for keyboard navigation. */
export function visibleRows(nodes: readonly FileNode[], expanded: Readonly<Record<NodeId, boolean>>): VisibleRow[] {
  const rows: VisibleRow[] = []
  const walk = (parentId: NodeId | null, depth: number): void => {
    for (const child of childrenOf(nodes, parentId)) {
      rows.push({ id: child.id, parentId: child.parentId, kind: child.kind, depth })
      if (child.kind === 'folder' && expanded[child.id]) walk(child.id, depth + 1)
    }
  }
  walk(null, 0)
  return rows
}
