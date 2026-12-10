import { languageOf } from '../model/language'

/** Letter badge with the language of a file name (P, Y or Z). */
export function FileBadge({ name }: { name: string }) {
  const language = languageOf(name)
  if (!language) return <span className="ft" aria-hidden="true" />
  return (
    <span className={`ft ${language.id}`} aria-hidden="true">
      {language.badge}
    </span>
  )
}
