import type { FileNode, ImportedFile, NodeId } from '../model/types'

export interface ImportResult {
  /** Files written (new or overwritten). */
  readonly imported: number
  /** Paths left out because their names break a rule or clash with an existing node. */
  readonly skipped: readonly string[]
}

/**
 * Where the workspace lives. The UI and the state only talk to this interface, so the storage can change
 * (localStorage today, the backend API later) without touching them. Broken rules reject with FileRuleError.
 */
export interface FileRepository {
  list(): Promise<FileNode[]>
  createFile(parentId: NodeId | null, name: string): Promise<FileNode>
  createFolder(parentId: NodeId | null, name: string): Promise<FileNode>
  rename(id: NodeId, name: string): Promise<void>
  move(id: NodeId, targetId: NodeId | null): Promise<void>
  remove(id: NodeId): Promise<void>
  /** Replaces the content of a file. */
  saveContent(id: NodeId, content: string): Promise<void>
  /** Adds the files under parentId, creating folders and overwriting same-path files. */
  importFiles(parentId: NodeId | null, files: readonly ImportedFile[]): Promise<ImportResult>
  /** Drops the whole workspace and keeps only these files, and these folders even if they are empty. */
  replaceAll(files: readonly ImportedFile[], folders: readonly string[]): Promise<ImportResult>
}
