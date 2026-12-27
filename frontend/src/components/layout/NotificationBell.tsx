import { Bell } from 'lucide-react'
import { useCallback, useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'

import { useAuth } from '../../context/AuthContext'
import { useDismiss } from '../../hooks/useDismiss'
import { useLoad } from '../../hooks/useLoad'
import { fromUtc } from '../../lib/format'
import {
  getNotifications,
  markNotificationsRead,
} from '../../services/tripDetailsService'

const REFRESH_MS = 30_000

/** Hidden when the notification service is not running; the rest of the app works without it. */
function NotificationBell() {
  const token = useAuth().token ?? ''
  const load = useCallback(() => getNotifications(token), [token])
  const { data, reload } = useLoad(load)
  const [isOpen, setIsOpen] = useState(false)
  const area = useRef<HTMLDivElement>(null)
  const close = useCallback(() => {
    setIsOpen(false)
    reload()
  }, [reload])
  useDismiss(area, isOpen, close)

  useEffect(() => {
    const timer = setInterval(reload, REFRESH_MS)
    return () => clearInterval(timer)
  }, [reload])

  if (!data) return null

  const unread = data.filter((item) => !item.read).length

  async function toggle() {
    if (isOpen) {
      close()
      return
    }
    setIsOpen(true)
    if (unread > 0) await markNotificationsRead(token).catch(() => undefined)
  }

  return (
    <div ref={area} className="relative">
      <button
        type="button"
        aria-label={`Notifications, ${unread} unread`}
        aria-expanded={isOpen}
        onClick={() => void toggle()}
        className="relative flex size-11 items-center justify-center rounded-full transition hover:bg-white/10"
      >
        <Bell aria-hidden className="size-6" strokeWidth={1.75} />
        {unread > 0 && (
          <span className="absolute right-0 top-0 min-w-5 rounded-full bg-red-600 px-1 text-center text-xs font-semibold leading-5 text-white">
            {unread}
          </span>
        )}
      </button>
      {isOpen && (
        <div className="absolute right-0 mt-2 max-h-96 w-80 max-w-[calc(100vw-2rem)] overflow-y-auto rounded-2xl border border-slate-200 bg-white p-2 text-slate-900 shadow-xl">
          {data.length === 0 && (
            <p className="p-4 text-center text-slate-600">Nothing new.</p>
          )}
          {data.map((item) => (
            <Link
              key={item.id}
              to={`/trips/${item.tripId}`}
              onClick={close}
              className="block rounded-lg p-3 text-sm hover:bg-slate-50"
            >
              <p className="font-semibold text-slate-900">{item.title}</p>
              <p className="text-slate-600">{item.message}</p>
              <p className="mt-1 text-xs text-slate-600">{fromUtc(item.visibleAt)}</p>
            </Link>
          ))}
        </div>
      )}
    </div>
  )
}

export default NotificationBell
