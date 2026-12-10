import Button from '@mui/material/Button'
import { Folder } from 'lucide-react'
import { useMemo, useRef, useState, type KeyboardEvent, type MouseEvent, type ReactNode } from 'react'
import { MSG } from '../messages'
import { validateName } from '../model/rules'
import { childrenOf, findNode, pathOf, targetFolderOf } from '../model/tree'
import type { FileNode, NodeId } from '../model/types'
import { useFiles } from '../state/filesContext'
import { DiskOpenMenu } from './DiskOpenMenu'
import { ExplorerToolbar } from './ExplorerToolbar'
import { NameRow } from './NameRow'
import { TreeMenu } from './TreeMenu'
import { TreeNode } from './TreeNode'
import { visibleRows } from './visibleRows'

interface MenuState {
  position: { top: number; left: number }
  /** Node under the pointer, or null for the empty area. */
  id: NodeId | null
}

/** Explorer pane: tree, header actions, context menu and keyboard navigation. Changes go through the state actions. */
export function Explorer() {
  const { state, actions } = useFiles()
  const { nodes, expanded, selectedId, edit } = state
  const treeRef = useRef<HTMLUListElement>(null)
  const [menu, setMenu] = useState<MenuState | null>(null)
  const [diskAnchor, setDiskAnchor] = useState<HTMLElement | null>(null)

  const rows = useMemo(() => visibleRows(nodes, expanded), [nodes, expanded])
  const tabStop = rows.some((row) => row.id === selectedId) ? selectedId : (rows[0]?.id ?? null)
  const targetFolder = targetFolderOf(nodes, selectedId)
  const targetText = targetFolder === null ? MSG.workspaceRootTarget : `${pathOf(nodes, targetFolder)}/`

  function nameRowFor(target: { parentId: NodeId | null } | { id: NodeId }, depth: number): ReactNode {
    if (!edit) return null
    if ('id' in target) {
      if (edit.mode !== 'rename' || edit.id !== target.id) return null
      const node = findNode(nodes, target.id)
      if (!node) return null
      return (
        <NameRow
          key="name-row"
          depth={depth}
          kind={node.kind}
          initial={node.name}
          validate={(name) => validateName(nodes, { name, kind: node.kind, parentId: node.parentId, ownId: node.id })}
          onCancel={actions.cancelEdit}
          onCommit={(name) => {
            actions.cancelEdit()
            if (name !== node.name) void actions.rename(node.id, name)
          }}
        />
      )
    }
    if (edit.mode !== 'create' || edit.parentId !== target.parentId) return null
    return (
      <NameRow
        key="name-row"
        depth={depth}
        kind={edit.kind}
        validate={(name) => validateName(nodes, { name, kind: edit.kind, parentId: edit.parentId })}
        onCancel={actions.cancelEdit}
        onCommit={(name) => {
          actions.cancelEdit()
          void actions.create(edit.kind, edit.parentId, name)
        }}
      />
    )
  }

  function onContext(event: MouseEvent, node: FileNode) {
    event.preventDefault()
    event.stopPropagation()
    actions.select(node.id)
    setMenu({ position: { top: event.clientY, left: event.clientX }, id: node.id })
  }

  const focusRow = (id: NodeId) => treeRef.current?.querySelector<HTMLElement>(`[data-id="${CSS.escape(id)}"]`)?.focus()

  function onKeyDown(event: KeyboardEvent<HTMLUListElement>) {
    const id = (event.target as HTMLElement).dataset.id
    if (id === undefined) return
    const index = rows.findIndex((row) => row.id === id)
    const row = rows[index]
    if (!row) return
    if (event.key === 'ArrowDown') focusRow(rows[Math.min(index + 1, rows.length - 1)].id)
    else if (event.key === 'ArrowUp') focusRow(rows[Math.max(index - 1, 0)].id)
    else if (event.key === 'ArrowRight' && row.kind === 'folder') {
      const next = rows[index + 1]
      if (!expanded[id]) actions.toggle(id)
      else if (next && next.depth > row.depth) focusRow(next.id)
    } else if (event.key === 'ArrowLeft') {
      if (row.kind === 'folder' && expanded[id]) actions.toggle(id)
      else if (row.parentId !== null) focusRow(row.parentId)
    } else if (event.key === 'F2') actions.startRename(id)
    else if (event.key === 'Delete') actions.openDialog({ kind: 'delete', id })
    else return
    event.preventDefault()
  }

  // Escape in the explorer drops the selection so the next file or folder goes to the root.
  function onEscape(event: KeyboardEvent) {
    if (event.key !== 'Escape' || selectedId === null || event.defaultPrevented) return
    event.preventDefault()
    actions.select(null)
  }

  const menuParent = menu?.id ? targetFolderOf(nodes, menu.id) : null
  const creatingAtRoot = edit?.mode === 'create' && edit.parentId === null
  const showEmpty = rows.length === 0 && !creatingAtRoot

  return (
    <aside className="explorer" aria-label={MSG.explorer} onKeyDown={onEscape}>
      <ExplorerToolbar
        targetText={targetText}
        onNewFile={() => actions.startCreate('file', targetFolder)}
        onNewFolder={() => actions.startCreate('folder', targetFolder)}
        onOpenDisk={(event) => setDiskAnchor(event.currentTarget)}
        onDownloadProject={() => void actions.download(null)}
      />

      <div
        className="tree-box"
        onContextMenu={(event) => {
          event.preventDefault()
          setMenu({ position: { top: event.clientY, left: event.clientX }, id: null })
        }}
        onClick={(event) => event.target === event.currentTarget && actions.select(null)}
      >
        <button
          type="button"
          className={`row root${selectedId === null ? ' selected' : ''}`}
          aria-pressed={selectedId === null}
          title={MSG.rootRowTip}
          onClick={() => actions.select(null)}
        >
          <Folder className="fold" size={16} strokeWidth={1.8} />
          <span className="name">{MSG.workspaceRoot}</span>
        </button>
        {showEmpty ? (
          <div className="tree-empty">
            <p>{MSG.emptyTree}</p>
            <Button size="small" variant="outlined" color="secondary" onClick={() => actions.startCreate('file', null)}>
              {MSG.createFile}
            </Button>
          </div>
        ) : (
          <ul className="tree" role="tree" aria-label={MSG.explorer} ref={treeRef} onKeyDown={onKeyDown}>
            {nameRowFor({ parentId: null }, 0)}
            {childrenOf(nodes, null).map((node) => (
              <TreeNode key={node.id} node={node} depth={0} tabStop={tabStop} nameRowFor={nameRowFor} onContext={onContext} />
            ))}
          </ul>
        )}
      </div>

      <TreeMenu
        position={menu?.position ?? null}
        onNode={Boolean(menu?.id)}
        onClose={() => setMenu(null)}
        onNewFile={() => actions.startCreate('file', menuParent)}
        onNewFolder={() => actions.startCreate('folder', menuParent)}
        onRename={() => menu?.id && actions.startRename(menu.id)}
        onMove={() => menu?.id && actions.openDialog({ kind: 'move', id: menu.id })}
        onDownload={() => void actions.download(menu?.id ?? null)}
        onDelete={() => menu?.id && actions.openDialog({ kind: 'delete', id: menu.id })}
      />

      <DiskOpenMenu
        anchorEl={diskAnchor}
        onClose={() => setDiskAnchor(null)}
        onPick={(kind, files) => void actions.openFromDisk(kind, files, targetFolder)}
      />
    </aside>
  )
}
