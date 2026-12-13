import { Inbox } from 'lucide-react'

export function EmptyState({ title, children }) {
  return <div className="state"><Inbox aria-hidden="true" /><strong>{title}</strong><p>{children}</p></div>
}
