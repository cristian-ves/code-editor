// Tones match the .phase classes in the stylesheet.
const TONES: Record<string, string> = { léxico: 'warn', sintáctico: 'vio', semántico: 'bad' }

export function PhaseLabel({ phase }: { phase: string }) {
  return <span className={`phase ${TONES[phase] ?? 'mute'}`}>{phase.charAt(0).toUpperCase() + phase.slice(1)}</span>
}
