import { languageOf, type LanguageId } from '../features/files/model/language'
import { filesUnder, findNode, pathOf } from '../features/files/model/tree'
import type { FileEntry, ImportedFile } from '../features/files/model/types'
import type { FilesState } from '../features/files/state/filesReducer'

export interface SelectedFile {
  readonly file: FileEntry
  /** Path from the workspace root, as the compiler API expects it. */
  readonly path: string
  /** Language of .y, .z and .pig files, the ones the compiler can run; null for any other file. */
  readonly language: LanguageId | null
  /** What the editor shows: the draft when there is one, otherwise the saved content. */
  readonly content: string
  /** True when the file has a draft that is not saved yet. */
  readonly dirty: boolean
}

/** The selected node when it is a file; null for a folder or no selection. */
export function selectedFile(state: FilesState): SelectedFile | null {
  const node = state.selectedId === null ? null : findNode(state.nodes, state.selectedId)
  if (node?.kind !== 'file') return null
  const draft = state.drafts[node.id]
  return {
    file: node,
    path: pathOf(state.nodes, node.id),
    language: languageOf(node.name)?.id ?? null,
    content: draft ?? node.content,
    dirty: draft !== undefined,
  }
}

/** Every file of the workspace as the editor shows it (drafts included), for the compiler API. */
export function workspaceFiles(state: Pick<FilesState, 'nodes' | 'drafts'>): ImportedFile[] {
  return filesUnder(state.nodes, null, state.drafts)
}
