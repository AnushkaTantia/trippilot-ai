import { useEffect, useEffectEvent, useRef } from 'react'
import { ClipboardList } from 'lucide-react'
import { Link, useLocation, useNavigate } from 'react-router-dom'

import { useAuth } from '../../context/AuthContext'
import { useAction } from '../../hooks/useAction'
import { ApiError } from '../../lib/api'
import { forgetGuestPlan, type GuestPlanIntent } from '../../lib/guestPlan'
import { approvePlan, claimGuestPlan } from '../../services/planningService'
import FullPageMessage from '../common/FullPageMessage'
import { Loading, primaryButton, Problem, secondaryButton } from '../ui/basics'

/** Somebody planned as a visitor and is signed in now: the plan moves into the account. */
function SaveGuestPlan({ guestKey }: { guestKey: string }) {
  const token = useAuth().token ?? ''
  const navigate = useNavigate()
  const intent = useLocation().state as Partial<GuestPlanIntent> | null
  const saving = useAction()
  const hasStarted = useRef(false)

  function save() {
    void saving.run(async () => {
      const session = await claimGuestPlan(guestKey, token).catch((error: unknown) => {
        if (error instanceof ApiError && error.status === 404) forgetGuestPlan(guestKey)
        throw error
      })
      forgetGuestPlan(guestKey)
      if (session.tripId) {
        navigate(`/trips/${session.tripId}`, { replace: true })
        return
      }
      if (!intent?.save) {
        navigate(`/plan/${session.id}`, { replace: true })
        return
      }
      const { tripId } = await approvePlan(session.id, token)
      navigate(`/trips/${tripId}`, {
        replace: true,
        state: {
          successMessage: 'Your trip is saved. The Booking tab shows what to book, and where.',
        },
      })
    })
  }

  const start = useEffectEvent(() => {
    // Somebody may have sent this link. Then we ask first, because the plan can have one owner.
    if (hasStarted.current || !intent?.title) return
    hasStarted.current = true
    save()
  })
  useEffect(() => start(), [])

  if (saving.error) {
    return (
      <FullPageMessage
        icon={ClipboardList}
        title="We could not open this plan"
        text="It may be older than 7 days, or it is already in another account."
      >
        <div className="w-full">
          <Problem text={saving.error} onRetry={save} />
        </div>
        <Link to="/plan" className={primaryButton}>
          Start a new plan
        </Link>
      </FullPageMessage>
    )
  }

  if (!intent?.title && !saving.isBusy) {
    return (
      <FullPageMessage
        icon={ClipboardList}
        title="Add this plan to your account?"
        text="It moves into your account. After that, this link no longer opens it for anyone else."
      >
        <button type="button" className={primaryButton} onClick={save}>
          Add it to my account
        </button>
        <Link to="/plan" className={secondaryButton}>
          Start a new plan
        </Link>
      </FullPageMessage>
    )
  }

  return (
    <div className="mx-auto max-w-6xl px-4 py-10 sm:px-6">
      <p role="status" className="mb-5 text-lg text-slate-700">
        {intent?.save ? 'Saving your trip...' : 'Opening your plan...'}
      </p>
      <Loading cards={2} />
    </div>
  )
}

export default SaveGuestPlan
