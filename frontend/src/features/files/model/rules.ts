import { languageOf } from './language'
import { findChildByName, findNode, isSameOrInside } from './tree'
import type { FileNode, NodeId, NodeKind } from './types'

// Domain rules. Each check returns the broken rule, or null when the change is allowed.

export type NameError = 'empty' | 'invalidChars' | 'needsExtension' | 'taken'
export type MoveError = 'notFound' | 'targetNotFolder' | 'intoItself' | 'taken'
export type RuleError = NameError | MoveError

/** Thrown by operations when a rule is broken; code says which one. */
export class FileRuleError extends Error {
  readonly code: RuleError

  constructor(code: RuleError) {
    super(code)
    this.name = 'FileRuleError'
    this.code = code
  }
}

export interface NameCheck {
  readonly name: string
  readonly kind: NodeKind
  readonly parentId: NodeId | null
  /** The node being renamed, so keeping its own name is not a duplicate. */
  readonly ownId?: NodeId
}

export function validateName(nodes: readonly FileNode[], { name, kind, parentId, ownId }: NameCheck): NameError | null {
  const trimmed = name.trim()
  if (!trimmed) return 'empty'
  if (/[\\/\s]/.test(trimmed)) return 'invalidChars'
  if (kind === 'file' && !languageOf(trimmed)) return 'needsExtension'
  const sameName = findChildByName(nodes, parentId, trimmed)
  if (sameName && sameName.id !== ownId) return 'taken'
  return null
}

/** A node can move to the root (null) or into a folder that is not itself nor one of its subfolders. */
export function validateMove(nodes: readonly FileNode[], id: NodeId, targetId: NodeId | null): MoveError | null {
  const node = findNode(nodes, id)
  if (!node) return 'notFound'
  if (targetId !== null) {
    const target = findNode(nodes, targetId)
    if (!target) return 'notFound'
    if (target.kind !== 'folder') return 'targetNotFolder'
    if (isSameOrInside(nodes, targetId, id)) return 'intoItself'
  }
  if (node.parentId === targetId) return null
  return findChildByName(nodes, targetId, node.name) ? 'taken' : null
}
