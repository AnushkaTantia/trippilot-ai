import { NavLink } from 'react-router-dom'

import { useAuth } from '../../context/AuthContext'
import { EXPLORE, HOME, PLAN, SIGN_IN, START, TRIPS } from './navigation'

/** On a phone the main pages are at the bottom, within reach of the thumb. */
function MobileNavigation() {
  const { isAuthenticated } = useAuth()
  const items = isAuthenticated ? [HOME, PLAN, TRIPS, EXPLORE] : [START, PLAN, EXPLORE, SIGN_IN]

  return (
    <nav
      aria-label="Main"
      className="fixed inset-x-0 bottom-0 z-40 flex border-t border-slate-200 bg-white pb-[env(safe-area-inset-bottom)] md:hidden"
    >
      {items.map(({ label, path, icon: Icon }) => (
        <NavLink
          key={path}
          to={path}
          end={path === START.path}
          className={({ isActive }) =>
            `flex min-h-16 min-w-0 flex-1 flex-col items-center justify-center gap-1 text-center text-[min(0.9375rem,5vw)] font-medium ${
              isActive ? 'text-brand-700' : 'text-slate-600'
            }`
          }
        >
          {({ isActive }) => (
            <>
              <span className={`rounded-full px-[min(1rem,4vw)] py-0.5 ${isActive ? 'bg-brand-100' : ''}`}>
                <Icon aria-hidden className="size-6" strokeWidth={1.75} />
              </span>
              {label}
            </>
          )}
        </NavLink>
      ))}
    </nav>
  )
}

export default MobileNavigation
