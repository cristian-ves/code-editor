import type { PickedFiles } from '../io/diskFiles'
import { findNode } from '../model/tree'
import type { FileNode, NodeId, NodeKind } from '../model/types'

// UI state of the file manager. The node list is a copy of what the repository returned last.

/** Inline name row in the tree: creating inside parentId, or renaming id. */
export type Edit = { readonly mode: 'create'; readonly kind: NodeKind; readonly parentId: NodeId | null } | { readonly mode: 'rename'; readonly id: NodeId }

export type Dialog =
  | { readonly kind: 'delete'; readonly id: NodeId }
  | { readonly kind: 'move'; readonly id: NodeId }
  | { readonly kind: 'replace'; readonly picked: PickedFiles }

export type ToastTone = 'ok' | 'info' | 'error'

export interface Toast {
  readonly id: number
  readonly message: string
  readonly tone: ToastTone
}

export interface FilesState {
  readonly status: 'loading' | 'ready' | 'failed'
  readonly nodes: readonly FileNode[]
  /** Selected node; null is the workspace root. */
  readonly selectedId: NodeId | null
  readonly expanded: Readonly<Record<NodeId, boolean>>
  readonly edit: Edit | null
  readonly dialog: Dialog | null
  readonly toast: Toast | null
  /** Unsaved text typed in the editor, by file id. A file without an entry shows its saved content. */
  readonly drafts: Readonly<Record<NodeId, string>>
}

export const initialFilesState: FilesState = {
  status: 'loading',
  nodes: [],
  selectedId: null,
  expanded: {},
  edit: null,
  dialog: null,
  toast: null,
  drafts: {},
}

export type FilesAction =
  | { type: 'loaded'; nodes: readonly FileNode[] }
  | { type: 'loadFailed' }
  | { type: 'select'; id: NodeId | null }
  | { type: 'toggle'; id: NodeId }
  | { type: 'expand'; id: NodeId | null }
  | { type: 'edit'; edit: Edit | null }
  | { type: 'dialog'; dialog: Dialog | null }
  | { type: 'toast'; message: string; tone: ToastTone }
  | { type: 'dismissToast' }
  | { type: 'draft'; id: NodeId; content: string }

export function filesReducer(state: FilesState, action: FilesAction): FilesState {
  switch (action.type) {
    case 'loaded': {
      const exists = (id: NodeId | null) => id === null || action.nodes.some((node) => node.id === id)
      return {
        ...state,
        status: 'ready',
        nodes: action.nodes,
        selectedId: exists(state.selectedId) ? state.selectedId : null,
        drafts: pendingDrafts(action.nodes, state.drafts),
      }
    }
    case 'loadFailed':
      return { ...state, status: 'failed' }
    case 'select':
      return { ...state, selectedId: action.id, expanded: withAncestors(state, action.id) }
    case 'toggle':
      return { ...state, expanded: { ...state.expanded, [action.id]: !state.expanded[action.id] } }
    case 'expand':
      return action.id === null ? state : { ...state, expanded: { ...state.expanded, [action.id]: true } }
    case 'edit':
      return { ...state, edit: action.edit }
    case 'dialog':
      return { ...state, dialog: action.dialog }
    case 'toast':
      return { ...state, toast: { id: Date.now(), message: action.message, tone: action.tone } }
    case 'dismissToast':
      return { ...state, toast: null }
    case 'draft': {
      const node = findNode(state.nodes, action.id)
      if (node?.kind !== 'file') return state
      // Typing back the saved text leaves nothing to save.
      if (node.content === action.content) {
        const { [action.id]: _unchanged, ...drafts } = state.drafts
        return { ...state, drafts }
      }
      return { ...state, drafts: { ...state.drafts, [action.id]: action.content } }
    }
  }
}

/** The open folders plus those that contain id, so that the selected node is visible in the tree. */
function withAncestors(state: FilesState, id: NodeId | null): FilesState['expanded'] {
  const expanded = { ...state.expanded }
  let parentId = id === null ? null : (findNode(state.nodes, id)?.parentId ?? null)
  while (parentId !== null) {
    expanded[parentId] = true
    parentId = findNode(state.nodes, parentId)?.parentId ?? null
  }
  return expanded
}

/** Keeps the drafts whose file still exists and still differs from what was saved. */
function pendingDrafts(nodes: readonly FileNode[], drafts: Readonly<Record<NodeId, string>>): Record<NodeId, string> {
  const pending: Record<NodeId, string> = {}
  for (const [id, content] of Object.entries(drafts)) {
    const node = findNode(nodes, id)
    if (node?.kind === 'file' && node.content !== content) pending[id] = content
  }
  return pending
}
