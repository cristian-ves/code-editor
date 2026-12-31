/** Functions and labels stand out, as in the quadruple table. */
function lineClass(line: string): string {
  if (/^(void|int) \w+\(\) \{$/.test(line)) return 'l quad-func'
  return /^\S+:$/.test(line) ? 'l quad-label' : 'l'
}

/** Read-only code with line numbers, drawn like the editor. */
export function CodeView({ code, label }: { code: string; label: string }) {
  return (
    <div className="code" role="region" aria-label={label}>
      {code.trimEnd().split('\n').map((line, index) => (
        <div key={index} className={lineClass(line)}>
          <span className="n">{index + 1}</span>
          <span className="tx">{line}</span>
        </div>
      ))}
    </div>
  )
}
