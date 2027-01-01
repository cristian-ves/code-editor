import JSZip from 'jszip'
import { languageOf } from '../model/language'
import type { ImportedFile } from '../model/types'

// Reading files the user picks on their disk and packing files into a .zip. Only .pig, .y and .z are read.

export interface PickedFiles {
  readonly files: ImportedFile[]
  /** Paths of the folders, which may be empty. Only a .zip tells them. */
  readonly folders: string[]
  /** Paths of files left out because their extension is not supported. */
  readonly ignored: string[]
}

/**
 * Reads the files of an <input type="file">. With a folder input, webkitRelativePath starts with the picked folder,
 * which is dropped so the paths are relative to it.
 */
export async function readPickedFiles(picked: readonly File[]): Promise<PickedFiles> {
  const files: ImportedFile[] = []
  const ignored: string[] = []
  for (const file of picked) {
    const segments = file.webkitRelativePath ? file.webkitRelativePath.split('/') : [file.name]
    const path = segments.length > 1 ? segments.slice(1).join('/') : file.name
    if (!languageOf(file.name)) ignored.push(path)
    else files.push({ path, content: await file.text() })
  }
  return { files, folders: [], ignored }
}

export async function readZip(zipFile: File): Promise<PickedFiles> {
  const zip = await JSZip.loadAsync(zipFile)
  const files: ImportedFile[] = []
  const folders: string[] = []
  const ignored: string[] = []
  for (const entry of Object.values(zip.files)) {
    if (entry.dir) folders.push(entry.name)
    else if (!languageOf(entry.name)) ignored.push(entry.name)
    else files.push({ path: entry.name, content: await entry.async('string') })
  }
  return { files, folders, ignored }
}

/** @param emptyFolders paths of the folders that no file would bring with it */
export async function buildZip(files: readonly ImportedFile[], emptyFolders: readonly string[]): Promise<Blob> {
  const zip = new JSZip()
  for (const folder of emptyFolders) zip.folder(folder)
  for (const file of files) zip.file(file.path, file.content)
  return zip.generateAsync({ type: 'blob' })
}
