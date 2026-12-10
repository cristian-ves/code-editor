// Domain types of the file manager. A workspace is a flat list of nodes linked by parentId (null = workspace root).

export type NodeId = string

export interface FileEntry {
  readonly kind: 'file'
  readonly id: NodeId
  readonly name: string
  readonly parentId: NodeId | null
  readonly content: string
}

export interface FolderEntry {
  readonly kind: 'folder'
  readonly id: NodeId
  readonly name: string
  readonly parentId: NodeId | null
}

export type FileNode = FileEntry | FolderEntry

export type NodeKind = FileNode['kind']

/** A file read from outside the workspace (disk, .zip). path is relative and uses '/' between folders. */
export interface ImportedFile {
  readonly path: string
  readonly content: string
}

export type IdFactory = () => NodeId
