export function ProgressBar({ label, value = 0 }) {
  const percent = Number.isFinite(value) ? Math.min(100, Math.max(0, value)) : 0
  return <div className="progress">
    <div className="progress-label"><span>{label}</span><strong>{percent}%</strong></div>
    <progress aria-label={label} value={percent} max="100" />
  </div>
}
