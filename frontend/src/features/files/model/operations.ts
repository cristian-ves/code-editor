import { FileRuleError, validateMove, validateName } from './rules'
import { findChildByName, findNode, isSameOrInside } from './tree'
import type { FileNode, IdFactory, ImportedFile, NodeId, NodeKind } from './types'

// Changes to the workspace. Each returns a new list and throws FileRuleError when a rule is broken.

export function createNode(
  nodes: readonly FileNode[],
  kind: NodeKind,
  parentId: NodeId | null,
  name: string,
  newId: IdFactory,
): { nodes: FileNode[]; created: FileNode } {
  const error = validateName(nodes, { name, kind, parentId })
  if (error) throw new FileRuleError(error)
  const base = { id: newId(), name: name.trim(), parentId }
  const created: FileNode = kind === 'file' ? { ...base, kind, content: '' } : { ...base, kind }
  return { nodes: [...nodes, created], created }
}

export function renameNode(nodes: readonly FileNode[], id: NodeId, name: string): FileNode[] {
  const node = findNode(nodes, id)
  if (!node) throw new FileRuleError('notFound')
  const error = validateName(nodes, { name, kind: node.kind, parentId: node.parentId, ownId: id })
  if (error) throw new FileRuleError(error)
  return nodes.map((item) => (item.id === id ? { ...item, name: name.trim() } : item))
}

export function moveNode(nodes: readonly FileNode[], id: NodeId, targetId: NodeId | null): FileNode[] {
  const error = validateMove(nodes, id, targetId)
  if (error) throw new FileRuleError(error)
  return nodes.map((item) => (item.id === id ? { ...item, parentId: targetId } : item))
}

/** Replaces the content of a file. */
export function saveContent(nodes: readonly FileNode[], id: NodeId, content: string): FileNode[] {
  const node = findNode(nodes, id)
  if (node?.kind !== 'file') throw new FileRuleError('notFound')
  return nodes.map((item) => (item.id === id ? { ...node, content } : item))
}

/** Removes the node and, for a folder, everything inside it. */
export function removeNode(nodes: readonly FileNode[], id: NodeId): FileNode[] {
  if (!findNode(nodes, id)) throw new FileRuleError('notFound')
  return nodes.filter((item) => !isSameOrInside(nodes, item.id, id))
}

/** The nodes with the folders of a path added under parentId, and the last of them; null if a name cannot be used. */
function withFolders(
  nodes: readonly FileNode[],
  parentId: NodeId | null,
  path: readonly string[],
  newId: IdFactory,
): { nodes: readonly FileNode[]; folderId: NodeId | null } | null {
  let next = nodes
  let folderId = parentId
  for (const name of path) {
    const existing = findChildByName(next, folderId, name)
    if (existing?.kind === 'file') return null
    if (existing) folderId = existing.id
    else if (validateName(next, { name, kind: 'folder', parentId: folderId })) return null
    else {
      const folder: FileNode = { kind: 'folder', id: newId(), name, parentId: folderId }
      next = [...next, folder]
      folderId = folder.id
    }
  }
  return { nodes: next, folderId }
}

/** Adds the folders of the given paths to the root. A path with an invalid name is left out. */
export function createFolders(nodes: readonly FileNode[], paths: readonly string[], newId: IdFactory): FileNode[] {
  let next = nodes
  for (const path of paths) next = withFolders(next, null, path.split('/').filter(Boolean), newId)?.nodes ?? next
  return [...next]
}

/**
 * Adds files under parentId, creating the folders of their paths. A file whose path already exists gets the new
 * content. A path with an invalid name, or that clashes with a node of the other kind, is returned in skipped.
 */
export function importFiles(
  nodes: readonly FileNode[],
  parentId: NodeId | null,
  files: readonly ImportedFile[],
  newId: IdFactory,
): { nodes: FileNode[]; skipped: string[] } {
  let next: FileNode[] = [...nodes]
  const skipped: string[] = []

  for (const file of files) {
    const parts = file.path.split('/').filter(Boolean)
    const fileName = parts.pop()
    const target = fileName ? withFolders(next, parentId, parts, newId) : null
    if (!fileName || !target) {
      skipped.push(file.path)
      continue
    }
    next = [...target.nodes]
    const { folderId } = target
    const existing = findChildByName(next, folderId, fileName)
    if (existing?.kind === 'folder') skipped.push(file.path)
    else if (existing) next = next.map((item) => (item.id === existing.id ? { ...existing, content: file.content } : item))
    else if (validateName(next, { name: fileName, kind: 'file', parentId: folderId })) skipped.push(file.path)
    else next = [...next, { kind: 'file', id: newId(), name: fileName, parentId: folderId, content: file.content }]
  }
  return { nodes: next, skipped }
}
