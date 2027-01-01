import { useCallback, useEffect, useMemo, useReducer, useRef, type ReactNode } from 'react'
import { downloadBlob, downloadText } from '../../../shared/browser/download'
import type { FileRepository } from '../data/FileRepository'
import { buildZip, readPickedFiles, readZip, type PickedFiles } from '../io/diskFiles'
import { MSG } from '../messages'
import { FileRuleError } from '../model/rules'
import { countFiles, emptyFoldersUnder, filesUnder, findNode, isSameOrInside, pathOf } from '../model/tree'
import type { NodeId } from '../model/types'
import { FilesContext, type DiskKind, type FilesActions } from './filesContext'
import { filesReducer, initialFilesState, type ToastTone } from './filesReducer'

/** Holds the file manager state and runs every change through the repository it receives. */
export function FilesProvider({ repository, children }: { repository: FileRepository; children: ReactNode }) {
  const [state, dispatch] = useReducer(filesReducer, initialFilesState)
  // Actions read the latest nodes without being recreated on every change.
  const nodesRef = useRef(state.nodes)
  const draftsRef = useRef(state.drafts)
  useEffect(() => {
    nodesRef.current = state.nodes
    draftsRef.current = state.drafts
  }, [state.nodes, state.drafts])

  const notify = useCallback((message: string, tone: ToastTone = 'ok') => dispatch({ type: 'toast', message, tone }), [])

  const reload = useCallback(async () => {
    dispatch({ type: 'loaded', nodes: await repository.list() })
  }, [repository])

  useEffect(() => {
    reload().catch((error: unknown) => {
      console.error('Failed to load files', error)
      dispatch({ type: 'loadFailed' })
    })
  }, [reload])

  // Runs a change, reloads the list and reports the outcome. Broken rules become a readable message.
  const run = useCallback(
    async (change: () => Promise<string | null>) => {
      try {
        const message = await change()
        await reload()
        if (message) notify(message)
      } catch (error) {
        if (error instanceof FileRuleError) notify(MSG.rules[error.code], 'error')
        else {
          console.error('File operation failed', error)
          notify(MSG.unexpected, 'error')
        }
      }
    },
    [reload, notify],
  )

  const replaceWorkspace = useCallback(
    (picked: PickedFiles) =>
      run(async () => {
        const result = await repository.replaceAll(picked.files, picked.folders)
        dispatch({ type: 'select', id: null })
        return MSG.opened(result.imported, picked.ignored.length + result.skipped.length)
      }),
    [repository, run],
  )

  const actions = useMemo<FilesActions>(() => {
    const nameOf = (id: NodeId) => findNode(nodesRef.current, id)?.name ?? ''
    return {
      select: (id) => dispatch({ type: 'select', id }),
      toggle: (id) => dispatch({ type: 'toggle', id }),
      startCreate: (kind, parentId) => {
        dispatch({ type: 'expand', id: parentId })
        dispatch({ type: 'edit', edit: { mode: 'create', kind, parentId } })
      },
      startRename: (id) => dispatch({ type: 'edit', edit: { mode: 'rename', id } }),
      cancelEdit: () => dispatch({ type: 'edit', edit: null }),
      openDialog: (dialog) => dispatch({ type: 'dialog', dialog }),
      closeDialog: () => dispatch({ type: 'dialog', dialog: null }),
      notify,
      dismissToast: () => dispatch({ type: 'dismissToast' }),

      create: (kind, parentId, name) =>
        run(async () => {
          const created = kind === 'file' ? await repository.createFile(parentId, name) : await repository.createFolder(parentId, name)
          dispatch({ type: 'expand', id: parentId })
          if (kind === 'folder') dispatch({ type: 'expand', id: created.id })
          dispatch({ type: 'select', id: created.id })
          return MSG.created(created.name)
        }),

      rename: (id, name) =>
        run(async () => {
          await repository.rename(id, name)
          return MSG.renamed(name.trim())
        }),

      move: (id, targetId) =>
        run(async () => {
          await repository.move(id, targetId)
          dispatch({ type: 'expand', id: targetId })
          return MSG.moved(nameOf(id), targetId === null ? MSG.workspaceRootTarget : pathOf(nodesRef.current, targetId))
        }),

      remove: (id) =>
        run(async () => {
          // The selection is cleared on reload if it was inside the removed node.
          const name = nameOf(id)
          await repository.remove(id)
          return MSG.deleted(name)
        }),

      openFromDisk: async (kind: DiskKind, picked, targetId) => {
        let result: PickedFiles
        try {
          result = kind === 'zip' ? await readZip(picked[0]) : await readPickedFiles(picked)
        } catch (error) {
          console.error('Failed to read files from disk', error)
          notify(kind === 'zip' ? MSG.zipFailed : MSG.readFailed, 'error')
          return
        }
        if (result.files.length === 0) {
          notify(MSG.nothingOpened, 'error')
          return
        }
        if (kind === 'files') {
          await run(async () => {
            const done = await repository.importFiles(targetId, result.files)
            dispatch({ type: 'expand', id: targetId })
            return MSG.opened(done.imported, result.ignored.length + done.skipped.length)
          })
        } else if (countFiles(nodesRef.current) === 0) await replaceWorkspace(result)
        else dispatch({ type: 'dialog', dialog: { kind: 'replace', picked: result } })
      },

      replaceWorkspace,

      setDraft: (id, content) => dispatch({ type: 'draft', id, content }),

      // The reload after saving drops the draft, since it now matches the saved content.
      saveFile: async (id) => {
        const content = draftsRef.current[id]
        if (content === undefined) return
        await run(async () => {
          await repository.saveContent(id, content)
          return MSG.saved(nameOf(id))
        })
      },

      saveAll: async () => {
        const drafts = Object.entries(draftsRef.current)
        if (drafts.length === 0) return
        await run(async () => {
          for (const [id, content] of drafts) await repository.saveContent(id, content)
          return MSG.savedAll(drafts.length)
        })
      },

      download: async (id) => {
        const nodes = nodesRef.current
        const drafts = draftsRef.current
        const node = id === null ? null : findNode(nodes, id)
        const unsaved = Object.keys(drafts).some((draft) => id === null || isSameOrInside(nodes, draft, id))
        if (node?.kind === 'file') {
          downloadText(node.name, drafts[node.id] ?? node.content)
          notify(MSG.downloaded(node.name, unsaved))
          return
        }
        const zipName = node ? `${node.name}.zip` : 'proyecto.zip'
        try {
          const folderId = node?.id ?? null
          const zip = await buildZip(filesUnder(nodes, folderId, drafts), emptyFoldersUnder(nodes, folderId))
          downloadBlob(zipName, zip)
          notify(MSG.downloaded(zipName, unsaved))
        } catch (error) {
          console.error('Failed to build the zip', error)
          notify(MSG.unexpected, 'error')
        }
      },
    }
  }, [repository, run, notify, replaceWorkspace])

  const value = useMemo(() => ({ state, actions }), [state, actions])
  return <FilesContext.Provider value={value}>{children}</FilesContext.Provider>
}
