import { Navigate, useLocation, useParams } from 'react-router-dom'

import GuestPlanner from '../components/planning/GuestPlanner'
import Planner from '../components/planning/Planner'
import SaveGuestPlan from '../components/planning/SaveGuestPlan'
import { useAuth } from '../context/AuthContext'

/**
 * Every visit starts with a clean page, except when the page itself moves from /plan to /plan/{id}:
 * a reply may still be arriving then, so the same page must stay.
 */
function PlanTripPage() {
  const { isAuthenticated, hasExpired } = useAuth()
  const { sessionId, guestKey } = useParams()
  const location = useLocation()
  const state = location.state as { pageKey?: string } | null
  const pageKey = state?.pageKey ?? location.key

  if (isAuthenticated) {
    return guestKey ? (
      <SaveGuestPlan key={guestKey} guestKey={guestKey} />
    ) : (
      <Planner key={pageKey} pageKey={pageKey} />
    )
  }

  // This plan is in an account, or somebody was signed out while planning.
  if (sessionId || (hasExpired && !guestKey)) {
    return <Navigate to="/login" replace state={{ from: location }} />
  }
  return <GuestPlanner key={pageKey} pageKey={pageKey} />
}

export default PlanTripPage
