import { Link } from 'react-router-dom'
import { ArrowUpRight } from 'lucide-react'
import { Card } from '../../../components/common/Card'
import { ResourceView } from '../../../components/common/ResourceView'
import { useResource } from '../../../hooks/useResource'

export function DashboardPanel({ title, detail, link, read, revision, children, className = '' }) {
  const resource = useResource(read, revision)
  return <Card className={`dashboard-panel ${className}`}><div className="panel-heading"><div><h2>{title}</h2>{detail && <small>{detail}</small>}</div>
    {link && <Link to={link} aria-label={`View all: ${title}`}>View all <ArrowUpRight size={14} /></Link>}</div>
    <ResourceView resource={resource} label={title.toLowerCase()}>{children}</ResourceView>
  </Card>
}
