import { CircleAlert } from 'lucide-react'
import { Button } from './Button'

export function ErrorState({ title, children, onRetry }) {
  return <div className="state state--error"><CircleAlert aria-hidden="true" /><strong>{title}</strong><p>{children}</p>
    {onRetry && <Button variant="secondary" onClick={onRetry}>Retry</Button>}
  </div>
}
