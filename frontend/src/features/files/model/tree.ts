import type { FileNode, FolderEntry, ImportedFile, NodeId } from './types'

// Read-only queries over the flat node list. Pure functions: no framework, no storage.

export function findNode(nodes: readonly FileNode[], id: NodeId): FileNode | null {
  return nodes.find((node) => node.id === id) ?? null
}

/** Folders first, then files, each group by name. */
export function childrenOf(nodes: readonly FileNode[], parentId: NodeId | null): FileNode[] {
  return nodes
    .filter((node) => node.parentId === parentId)
    .sort((a, b) => (a.kind === b.kind ? a.name.localeCompare(b.name) : a.kind === 'folder' ? -1 : 1))
}

export function findChildByName(nodes: readonly FileNode[], parentId: NodeId | null, name: string): FileNode | null {
  return nodes.find((node) => node.parentId === parentId && node.name === name) ?? null
}

/** Path from the workspace root, such as "modelos/Persona.z". */
export function pathOf(nodes: readonly FileNode[], id: NodeId): string {
  const parts: string[] = []
  let current = findNode(nodes, id)
  while (current) {
    parts.unshift(current.name)
    current = current.parentId === null ? null : findNode(nodes, current.parentId)
  }
  return parts.join('/')
}

/** The node at a path from the workspace root ("carpeta/archivo.y"), or null. */
export function findByPath(nodes: readonly FileNode[], path: string): FileNode | null {
  let current: FileNode | null = null
  for (const part of path.split('/').filter(Boolean)) {
    current = findChildByName(nodes, current?.id ?? null, part)
    if (!current) return null
  }
  return current
}

/** True when id is ancestorId itself or lies somewhere below it. */
export function isSameOrInside(nodes: readonly FileNode[], id: NodeId | null, ancestorId: NodeId): boolean {
  let current = id === null ? null : findNode(nodes, id)
  while (current) {
    if (current.id === ancestorId) return true
    current = current.parentId === null ? null : findNode(nodes, current.parentId)
  }
  return false
}

export function folders(nodes: readonly FileNode[]): FolderEntry[] {
  return nodes.filter((node): node is FolderEntry => node.kind === 'folder')
}

export function countFiles(nodes: readonly FileNode[]): number {
  return nodes.filter((node) => node.kind === 'file').length
}

/** Folder where something new goes when id is selected: the folder itself, or the parent of a file. */
export function targetFolderOf(nodes: readonly FileNode[], id: NodeId | null): NodeId | null {
  if (id === null) return null
  const node = findNode(nodes, id)
  if (!node) return null
  return node.kind === 'folder' ? node.id : node.parentId
}

/** Paths, relative to folderId, of the folders under it that have nothing inside. */
export function emptyFoldersUnder(nodes: readonly FileNode[], folderId: NodeId | null): string[] {
  const base = folderId === null ? '' : `${pathOf(nodes, folderId)}/`
  return folders(nodes)
    .filter((folder) => folder.id !== folderId && (folderId === null || isSameOrInside(nodes, folder.id, folderId)))
    .filter((folder) => childrenOf(nodes, folder.id).length === 0)
    .map((folder) => pathOf(nodes, folder.id).slice(base.length))
}

/**
 * Every file under folderId (null = whole workspace), with paths relative to that folder. A file with an entry in
 * drafts gives that text instead of its saved content.
 */
export function filesUnder(
  nodes: readonly FileNode[],
  folderId: NodeId | null,
  drafts: Readonly<Record<NodeId, string>> = {},
): ImportedFile[] {
  const result: ImportedFile[] = []
  const walk = (parentId: NodeId | null, prefix: string): void => {
    for (const child of childrenOf(nodes, parentId)) {
      const path = prefix ? `${prefix}/${child.name}` : child.name
      if (child.kind === 'folder') walk(child.id, path)
      else result.push({ path, content: drafts[child.id] ?? child.content })
    }
  }
  walk(folderId, '')
  return result
}
