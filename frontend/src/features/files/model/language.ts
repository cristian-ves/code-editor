export type LanguageId = 'zetariano' | 'y' | 'pig'

export interface Language {
  readonly id: LanguageId
  readonly extension: string
  readonly label: string
  readonly badge: string
}

export const LANGUAGES: readonly Language[] = [
  { id: 'zetariano', extension: '.z', label: 'Zetariano', badge: 'Z' },
  { id: 'y', extension: '.y', label: 'Y?', badge: 'Y' },
  { id: 'pig', extension: '.pig', label: 'Pig Latin', badge: 'P' },
]

export function languageOf(fileName: string): Language | null {
  const lower = fileName.toLowerCase()
  return LANGUAGES.find((language) => lower.endsWith(language.extension)) ?? null
}
