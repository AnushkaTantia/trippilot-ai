import { Activity, Inbox, Search, Wrench } from 'lucide-react'
import { NavLink, Route, Routes } from 'react-router-dom'

import FindView from '../components/admin/FindView'
import MessagesView from '../components/admin/MessagesView'
import OverviewView from '../components/admin/OverviewView'
import PaymentView from '../components/admin/PaymentView'
import PersonView from '../components/admin/PersonView'
import ProblemsView from '../components/admin/ProblemsView'
import { useAuth } from '../context/AuthContext'
import NotFoundPage from './NotFoundPage'

const PARTS = [
  { to: '/admin', label: 'Overview', icon: Activity },
  { to: '/admin/find', label: 'Find', icon: Search },
  { to: '/admin/messages', label: 'Messages', icon: Inbox },
  { to: '/admin/problems', label: 'Problems', icon: Wrench },
]

/** For those who run TripPilot. The server checks it too: others would only see empty pages here. */
function AdminPage() {
  const { user } = useAuth()
  if (!user?.admin) return <NotFoundPage />

  return (
    <>
      <nav aria-label="Admin area" className="border-b border-slate-200 bg-white">
        <ul className="mx-auto flex max-w-6xl flex-wrap gap-x-1 px-2 sm:px-4">
          {PARTS.map(({ to, label, icon: Icon }) => (
            <li key={to}>
              <NavLink
                to={to}
                end={to === '/admin'}
                className={({ isActive }) =>
                  `flex min-h-12 items-center gap-2 border-b-3 px-3 font-semibold ${
                    isActive ? 'border-brand-700 text-brand-800' : 'border-transparent text-slate-600 hover:text-slate-900'
                  }`
                }
              >
                <Icon aria-hidden className="hidden size-5 sm:block" strokeWidth={1.75} />
                {label}
              </NavLink>
            </li>
          ))}
        </ul>
      </nav>
      <Routes>
        <Route index element={<OverviewView />} />
        <Route path="find" element={<FindView />} />
        <Route path="people/:personId" element={<PersonView />} />
        <Route path="payments/:paymentId" element={<PaymentView />} />
        <Route path="messages" element={<MessagesView />} />
        <Route path="problems" element={<ProblemsView />} />
        <Route path="*" element={<NotFoundPage />} />
      </Routes>
    </>
  )
}

export default AdminPage
