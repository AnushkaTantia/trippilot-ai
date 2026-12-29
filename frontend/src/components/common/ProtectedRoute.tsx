import { CloudOff } from 'lucide-react'
import { Navigate, Outlet, useLocation } from 'react-router-dom'

import { useAuth } from '../../context/AuthContext'
import AgreeAgain from '../policy/AgreeAgain'
import { Loading, primaryButton } from '../ui/basics'
import FullPageMessage from './FullPageMessage'

const WITHOUT_TERMS = ['/account', '/devices']

interface ProtectedRouteProps {
  /** Visitors may come in too. The page decides what they see. */
  isOpen?: boolean
}

function ProtectedRoute({ isOpen = false }: ProtectedRouteProps) {
  const { user, isAuthenticated, isLoading, isUnreachable } = useAuth()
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

  // Whoever does not agree can still take their data and leave.
  if (user && !user.agreedToPolicies && !WITHOUT_TERMS.includes(location.pathname)) return <AgreeAgain />
  if (isAuthenticated || isOpen) return <Outlet />
  return <Navigate to="/login" replace state={{ from: location }} />
}

export default ProtectedRoute
