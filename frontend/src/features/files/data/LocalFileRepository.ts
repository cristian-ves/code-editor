import { createFolders, createNode, importFiles, moveNode, removeNode, renameNode, saveContent } from '../model/operations'
import type { FileNode, IdFactory, ImportedFile, NodeId } from '../model/types'
import type { FileRepository, ImportResult } from './FileRepository'
import { SAMPLE_FILES } from './sampleFiles'

// v2 brought new sample files; data saved under v1 stays where it is.
const STORAGE_KEY = 'contacto-alien.files.v2'

function isNode(value: unknown): value is FileNode {
  if (typeof value !== 'object' || value === null) return false
  const item = value as Record<string, unknown>
  const common =
    typeof item.id === 'string' &&
    typeof item.name === 'string' &&
    (item.parentId === null || typeof item.parentId === 'string')
  if (!common) return false
  return item.kind === 'folder' || (item.kind === 'file' && typeof item.content === 'string')
}

/** Keeps the workspace in localStorage. The first read (or unreadable data) starts from the sample files. */
export class LocalFileRepository implements FileRepository {
  private readonly storage: Storage
  private readonly newId: IdFactory

  constructor(storage: Storage = window.localStorage, newId: IdFactory = () => crypto.randomUUID()) {
    this.storage = storage
    this.newId = newId
  }

  async list(): Promise<FileNode[]> {
    return this.read()
  }

  async createFile(parentId: NodeId | null, name: string): Promise<FileNode> {
    return this.create('file', parentId, name)
  }

  async createFolder(parentId: NodeId | null, name: string): Promise<FileNode> {
    return this.create('folder', parentId, name)
  }

  async rename(id: NodeId, name: string): Promise<void> {
    this.write(renameNode(this.read(), id, name))
  }

  async move(id: NodeId, targetId: NodeId | null): Promise<void> {
    this.write(moveNode(this.read(), id, targetId))
  }

  async remove(id: NodeId): Promise<void> {
    this.write(removeNode(this.read(), id))
  }

  async saveContent(id: NodeId, content: string): Promise<void> {
    this.write(saveContent(this.read(), id, content))
  }

  async importFiles(parentId: NodeId | null, files: readonly ImportedFile[]): Promise<ImportResult> {
    return this.importInto(this.read(), parentId, files)
  }

  async replaceAll(files: readonly ImportedFile[], folders: readonly string[]): Promise<ImportResult> {
    return this.importInto(createFolders([], folders, this.newId), null, files)
  }

  private create(kind: FileNode['kind'], parentId: NodeId | null, name: string): FileNode {
    const { nodes, created } = createNode(this.read(), kind, parentId, name, this.newId)
    this.write(nodes)
    return created
  }

  private importInto(start: FileNode[], parentId: NodeId | null, files: readonly ImportedFile[]): ImportResult {
    const { nodes, skipped } = importFiles(start, parentId, files, this.newId)
    this.write(nodes)
    return { imported: files.length - skipped.length, skipped }
  }

  private read(): FileNode[] {
    const raw = this.storage.getItem(STORAGE_KEY)
    if (raw !== null) {
      try {
        const parsed: unknown = JSON.parse(raw)
        if (Array.isArray(parsed) && parsed.every(isNode)) return parsed
      } catch {
        // Unreadable data falls through to the sample workspace.
      }
    }
    const { nodes } = importFiles([], null, SAMPLE_FILES, this.newId)
    this.write(nodes)
    return nodes
  }

  private write(nodes: readonly FileNode[]): void {
    this.storage.setItem(STORAGE_KEY, JSON.stringify(nodes))
  }
}
