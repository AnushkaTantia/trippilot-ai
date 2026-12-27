import { CloudOff } from 'lucide-react'
import { Navigate, Outlet, useLocation } from 'react-router-dom'

import { useAuth } from '../../context/AuthContext'
import { Loading, primaryButton } from '../ui/basics'
import FullPageMessage from './FullPageMessage'

function ProtectedRoute() {
  const { isAuthenticated, isLoading, isUnreachable } = useAuth()
  const location = useLocation()

  if (isLoading) {
    return (
      <div className="mx-auto max-w-6xl px-4 py-10 sm:px-6">
        <Loading cards={2} />
      </div>
    )
  }

  if (isUnreachable) {
    return (
      <FullPageMessage
        icon={CloudOff}
        title="We cannot reach TripPilot"
        text="Check your internet connection. If it works, the problem is on our side: please try again in a minute."
      >
        <button type="button" className={primaryButton} onClick={() => window.location.reload()}>
          Try again
        </button>
      </FullPageMessage>
    )
  }

  if (isAuthenticated) return <Outlet />

  // Someone who comes from the search on the home page is most likely new here.
  const isNew = location.pathname === '/plan' && location.search !== ''
  return <Navigate to={isNew ? '/register' : '/login'} replace state={{ from: location }} />
}

export default ProtectedRoute
