import { useId, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { Bell, Check } from 'lucide-react'
import { useNotifications } from '../../hooks/useNotifications'
import { markAllRead, markRead } from '../../services/notificationApi'
import { ResourceView } from '../common/ResourceView'
import { Button } from '../common/Button'

export function NotificationBell() {
  const id = useId()
  const popup = useRef(null)
  const lock = useRef(false)
  const [busy, setBusy] = useState(false)
  const [message, setMessage] = useState('')
  const notifications = useNotifications()
  const unread = notifications.data?.filter(note => !note.read).length

  async function update(id) {
    if (lock.current) return
    lock.current = true
    setBusy(true)
    setMessage('')
    try {
      if (id === undefined) await markAllRead()
      else await markRead(id)
    } catch (error) {
      setMessage(error.message)
    } finally {
      lock.current = false
      setBusy(false)
    }
  }
  return <><button className="toolbar-icon bell" popoverTarget={id} aria-label={unread === undefined ? 'Notifications' : `Notifications, ${unread} unread`}>
    <Bell size={19} />{unread !== undefined && <span>{unread}</span>}</button>
    <section id={id} ref={popup} popover="auto" className="user-popover notifications-pop" aria-label="Recent notifications"
      onToggle={event => { if (event.newState === 'open' && !notifications.loading) notifications.retry() }}>
      <div className="pop-heading"><h2>Notifications</h2><Button variant="quiet" disabled={!unread || busy} onClick={() => update()}>Mark all read</Button></div>
      <ResourceView resource={notifications} label="notifications">{items => items.length ?
        <ul className="notice-list">{items.slice(0, 5).map(note => <li key={note.id}>
          <strong><Link to={note.link || '/notifications'}>{note.title}</Link></strong><p>{note.message}</p>
          {note.read ? <small>Read</small> : <Button variant="quiet" disabled={busy} onClick={() => update(note.id)}><Check size={14} />Mark as read</Button>}
        </li>)}</ul> : <p>No notifications yet.</p>}</ResourceView>
      {message && <p className="form-alert" role="alert">{message}</p>}
      <Link to="/notifications" onClick={() => popup.current.hidePopover()}>View all notifications</Link>
    </section></>
}
