import { Link, NavLink } from 'react-router-dom'

import { useAuth } from '../../context/AuthContext'
import { Logo } from '../ui/Logo'
import AccountMenu from './AccountMenu'
import { EXPLORE, PLAN, TRIPS } from './navigation'
import NotificationBell from './NotificationBell'

function Header() {
  const { isAuthenticated, isLoading } = useAuth()
  const items = isAuthenticated ? [PLAN, TRIPS, EXPLORE] : [PLAN, EXPLORE]

  return (
    <header className="sticky top-0 z-40 bg-brand-900 text-white">
      <div className="mx-auto flex min-h-18 max-w-6xl flex-wrap items-center gap-x-4 px-4 sm:px-6 md:gap-x-8">
        <Link to={isAuthenticated ? '/dashboard' : '/'} aria-label="TripPilot, home">
          <Logo />
        </Link>

        <nav aria-label="Main" className="hidden h-18 items-stretch gap-2 md:flex">
          {items.map((item) => (
            <NavLink
              key={item.path}
              to={item.path}
              className={({ isActive }) =>
                `flex items-center border-b-3 px-3 pt-0.5 text-lg font-medium transition ${
                  isActive
                    ? 'border-accent-400 text-white'
                    : 'border-transparent text-brand-100 hover:text-white'
                }`
              }
            >
              {item.label}
            </NavLink>
          ))}
        </nav>

        <div className="ml-auto flex items-center gap-2 sm:gap-3">
          {isAuthenticated && (
            <>
              <NotificationBell />
              <AccountMenu />
            </>
          )}
          {!isAuthenticated && !isLoading && (
            <>
              <Link
                to="/login"
                className="rounded-xl px-3 py-2 text-base font-semibold hover:bg-white/10"
              >
                Sign in
              </Link>
              <Link
                to="/register"
                className="hidden rounded-xl bg-white px-4 py-2 text-base font-semibold text-brand-900 hover:bg-brand-100 sm:block"
              >
                Create account
              </Link>
            </>
          )}
        </div>
      </div>
    </header>
  )
}

export default Header
