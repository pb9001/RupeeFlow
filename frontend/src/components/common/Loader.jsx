import { LoaderCircle } from 'lucide-react'

export function Loader({ label = 'Loading…' }) {
  return <span className="loader" role="status"><LoaderCircle size={18} className="spin" />{label}</span>
}
