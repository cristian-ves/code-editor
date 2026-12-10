import JSZip from 'jszip'
import { languageOf } from '../model/language'
import type { ImportedFile } from '../model/types'

// Reading files the user picks on their disk and packing files into a .zip. Only .pig, .y and .z are read.

export interface PickedFiles {
  readonly files: ImportedFile[]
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
  return { files, ignored }
}

export async function readZip(zipFile: File): Promise<PickedFiles> {
  const zip = await JSZip.loadAsync(zipFile)
  const files: ImportedFile[] = []
  const ignored: string[] = []
  for (const entry of Object.values(zip.files)) {
    if (entry.dir) continue
    if (!languageOf(entry.name)) ignored.push(entry.name)
    else files.push({ path: entry.name, content: await entry.async('string') })
  }
  return { files, ignored }
}

export async function buildZip(files: readonly ImportedFile[]): Promise<Blob> {
  const zip = new JSZip()
  for (const file of files) zip.file(file.path, file.content)
  return zip.generateAsync({ type: 'blob' })
}
