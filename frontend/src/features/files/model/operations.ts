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
    let folderId = parentId
    let clash = !fileName

    for (const part of parts) {
      if (clash) break
      const existing = findChildByName(next, folderId, part)
      if (existing?.kind === 'file') clash = true
      else if (existing) folderId = existing.id
      else if (validateName(next, { name: part, kind: 'folder', parentId: folderId })) clash = true
      else {
        const folder: FileNode = { kind: 'folder', id: newId(), name: part, parentId: folderId }
        next = [...next, folder]
        folderId = folder.id
      }
    }
    if (clash || !fileName) {
      skipped.push(file.path)
      continue
    }

    const existing = findChildByName(next, folderId, fileName)
    if (existing?.kind === 'folder') skipped.push(file.path)
    else if (existing) next = next.map((item) => (item.id === existing.id ? { ...existing, content: file.content } : item))
    else if (validateName(next, { name: fileName, kind: 'file', parentId: folderId })) skipped.push(file.path)
    else next = [...next, { kind: 'file', id: newId(), name: fileName, parentId: folderId, content: file.content }]
  }
  return { nodes: next, skipped }
}
