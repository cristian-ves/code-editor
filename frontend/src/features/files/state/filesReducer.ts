import type { PickedFiles } from '../io/diskFiles'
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
}

export const initialFilesState: FilesState = {
  status: 'loading',
  nodes: [],
  selectedId: null,
  expanded: {},
  edit: null,
  dialog: null,
  toast: null,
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

export function filesReducer(state: FilesState, action: FilesAction): FilesState {
  switch (action.type) {
    case 'loaded': {
      const exists = (id: NodeId | null) => id === null || action.nodes.some((node) => node.id === id)
      return { ...state, status: 'ready', nodes: action.nodes, selectedId: exists(state.selectedId) ? state.selectedId : null }
    }
    case 'loadFailed':
      return { ...state, status: 'failed' }
    case 'select':
      return { ...state, selectedId: action.id }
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
  }
}
