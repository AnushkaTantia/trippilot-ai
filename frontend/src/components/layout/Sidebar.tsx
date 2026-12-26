import { NavLink } from 'react-router-dom'

const navigationItems = [
  { label: 'Dashboard', path: '/dashboard', icon: '⌂' },
  { label: 'Plan a trip', path: '/plan', icon: '✦' },
  { label: 'My Trips', path: '/trips', icon: '✈' },
  { label: 'Destinations', path: '/destinations', icon: '◎' },
  { label: 'Preferences', path: '/preferences', icon: '☰' },
]

/** Replaces the sidebar on small screens. */
export function MobileNavigation() {
  return (
    <nav className="fixed inset-x-0 bottom-0 z-[1100] flex border-t border-slate-800 bg-slate-950 lg:hidden">
      {navigationItems.map((item) => (
        <NavLink
          key={item.path}
          to={item.path}
          className={({ isActive }) =>
            `flex min-w-0 flex-1 flex-col items-center gap-0.5 px-1 py-2 text-[11px] ${
              isActive ? 'text-sky-400' : 'text-slate-400'
            }`
          }
        >
          <span className="text-base">{item.icon}</span>
          <span className="max-w-full truncate">{item.label}</span>
        </NavLink>
      ))}
    </nav>
  )
}

function Sidebar() {
  return (
    <aside className="sticky top-0 hidden h-screen shrink-0 lg:flex w-64 flex-col border-r border-slate-800 bg-slate-950 text-white">
      <div className="border-b border-slate-800 px-6 py-6">
        <h1 className="text-2xl font-bold tracking-tight">
          TripPilot<span className="text-sky-400"> AI</span>
        </h1>
        <p className="mt-1 text-xs text-slate-400">
          Your intelligent travel companion
        </p>
      </div>

      <nav className="flex-1 space-y-2 px-4 py-6">
        <p className="mb-4 px-3 text-xs font-semibold uppercase tracking-wider text-slate-500">
          Workspace
        </p>

        {navigationItems.map((item) => (
          <NavLink
            key={item.path}
            to={item.path}
            className={({ isActive }) =>
              `flex items-center gap-3 rounded-lg px-3 py-3 text-sm font-medium transition ${
                isActive
                  ? 'bg-sky-500/10 text-sky-400'
                  : 'text-slate-400 hover:bg-slate-800 hover:text-white'
              }`
            }
          >
            <span className="text-lg">{item.icon}</span>
            {item.label}
          </NavLink>
        ))}
      </nav>

      <div className="border-t border-slate-800 p-5">
        <p className="text-sm font-medium text-white">TripPilot AI</p>
        <p className="mt-1 text-xs text-slate-500">
          Plan smarter. Travel better.
        </p>
      </div>
    </aside>
  )
}

export default Sidebar