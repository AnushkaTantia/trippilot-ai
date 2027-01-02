import { ChevronDown, CircleQuestionMark, CircleUserRound, LogOut, ShieldCheck, SlidersHorizontal, UsersRound } from 'lucide-react'
import { useCallback, useRef, useState } from 'react'
import { Link } from 'react-router-dom'

import { useAuth } from '../../context/AuthContext'
import { useAction } from '../../hooks/useAction'
import { useDismiss } from '../../hooks/useDismiss'

const item =
  'flex w-full items-center gap-3 rounded-lg px-3 py-2.5 text-left text-base font-medium text-slate-800 hover:bg-slate-100'

function AccountMenu() {
  const { user, logout } = useAuth()
  const leaving = useAction()
  const [isOpen, setIsOpen] = useState(false)
  const area = useRef<HTMLDivElement>(null)
  const close = useCallback(() => setIsOpen(false), [])
  useDismiss(area, isOpen, close)

  if (!user) return null

  const name = [user.firstName, user.lastName].filter(Boolean).join(' ')
  const initials = `${user.firstName?.[0] ?? ''}${user.lastName?.[0] ?? ''}`.toUpperCase()

  return (
    <div ref={area} className="relative">
      <button
        type="button"
        aria-label="Your account"
        aria-expanded={isOpen}
        onClick={() => setIsOpen((open) => !open)}
        className="flex items-center gap-1.5 rounded-full p-1 pr-2 transition hover:bg-white/10"
      >
        <span className="flex size-10 items-center justify-center rounded-full bg-brand-100 text-base font-semibold text-brand-900">
          {initials || 'T'}
        </span>
        <ChevronDown aria-hidden className="size-4" />
      </button>

      {isOpen && (
        <div className="absolute right-0 mt-2 w-64 rounded-2xl border border-slate-200 bg-white p-2 text-slate-900 shadow-xl">
          <div className="border-b border-slate-100 px-3 pb-3 pt-2">
            <p className="truncate font-semibold">{name}</p>
            <p className="truncate text-sm text-slate-600">{user.email}</p>
          </div>
          <Link to="/account" onClick={close} className={`${item} mt-2`}>
            <CircleUserRound aria-hidden className="size-5 text-slate-500" />
            My account
          </Link>
          <Link to="/travellers" onClick={close} className={item}>
            <UsersRound aria-hidden className="size-5 text-slate-500" />
            My travellers
          </Link>
          <Link to="/preferences" onClick={close} className={item}>
            <SlidersHorizontal aria-hidden className="size-5 text-slate-500" />
            Travel preferences
          </Link>
          <Link to="/help" onClick={close} className={item}>
            <CircleQuestionMark aria-hidden className="size-5 text-slate-500" />
            Help
          </Link>
          {user.admin && (
            <Link to="/admin" onClick={close} className={item}>
              <ShieldCheck aria-hidden className="size-5 text-slate-500" />
              Admin area
            </Link>
          )}
          <button
            type="button"
            disabled={leaving.isBusy}
            onClick={() => void leaving.run(() => logout())}
            className={item}
          >
            <LogOut aria-hidden className="size-5 text-slate-500" />
            {leaving.isBusy ? 'Signing out...' : 'Sign out'}
          </button>
          {leaving.error && (
            <p role="alert" className="px-3 pb-2 text-sm text-red-800">
              You are still signed in. {leaving.error}
            </p>
          )}
        </div>
      )}
    </div>
  )
}

export default AccountMenu
