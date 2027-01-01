import { createContext, useContext } from 'react'
import type { PickedFiles } from '../io/diskFiles'
import type { NodeId, NodeKind } from '../model/types'
import type { Dialog, FilesState, ToastTone } from './filesReducer'

export type DiskKind = 'files' | 'folder' | 'zip'

export interface FilesActions {
  select(id: NodeId | null): void
  toggle(id: NodeId): void
  startCreate(kind: NodeKind, parentId: NodeId | null): void
  startRename(id: NodeId): void
  cancelEdit(): void
  openDialog(dialog: Dialog): void
  closeDialog(): void
  notify(message: string, tone: ToastTone): void
  dismissToast(): void
  create(kind: NodeKind, parentId: NodeId | null, name: string): Promise<void>
  rename(id: NodeId, name: string): Promise<void>
  move(id: NodeId, targetId: NodeId | null): Promise<void>
  remove(id: NodeId): Promise<void>
  /** Single files go into targetId; a folder or .zip replaces the workspace (asking first when it has files). */
  openFromDisk(kind: DiskKind, picked: readonly File[], targetId: NodeId | null): Promise<void>
  replaceWorkspace(picked: PickedFiles): Promise<void>
  /** Keeps what the editor shows for a file without saving it. */
  setDraft(id: NodeId, content: string): void
  /** Saves the draft of a file, if it has one. */
  saveFile(id: NodeId): Promise<void>
  /** Saves every draft. */
  saveAll(): Promise<void>
  /** Downloads a file, or a folder as .zip, as the editor shows it; null downloads the whole workspace. */
  download(id: NodeId | null): Promise<void>
}

export interface FilesContextValue {
  readonly state: FilesState
  readonly actions: FilesActions
}

export const FilesContext = createContext<FilesContextValue | null>(null)

export function useFiles(): FilesContextValue {
  const value = useContext(FilesContext)
  if (!value) throw new Error('useFiles must be used inside <FilesProvider>')
  return value
}
