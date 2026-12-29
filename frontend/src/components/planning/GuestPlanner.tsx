import { ClipboardList, MessagesSquare } from 'lucide-react'
import { useEffect, useEffectEvent, useRef, useState } from 'react'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom'

import { useLoad } from '../../hooks/useLoad'
import { usePlanning } from '../../hooks/usePlanning'
import { ApiError } from '../../lib/api'
import { keepFitting } from '../../lib/choices'
import { errorText } from '../../lib/format'
import {
  backToGuestPlan,
  forgetGuestPlan,
  guestPlanPath,
  lastGuestPlan,
  rememberGuestPlan,
} from '../../lib/guestPlan'
import { isComplete, readPlanLink } from '../../lib/planLink'
import {
  chooseAsGuest,
  getGuestOptions,
  getGuestPlaces,
  getGuestPlan,
  getPlannerStatus,
  planAsGuest,
} from '../../services/planningService'
import type { GuestPlan, PlanRequest } from '../../types/planning'
import FullPageMessage from '../common/FullPageMessage'
import { accentButton, Card, Page, primaryButton, secondaryButton, textButton } from '../ui/basics'
import ModeSwitch, { type PlanMode } from './ModeSwitch'
import PlanForm from './PlanForm'
import PlannerLayout from './PlannerLayout'

const loadStatus = () => getPlannerStatus('')

/** Planning without an account. An account is only needed to save the plan or to use the AI chat. */
function GuestPlanner({ pageKey }: { pageKey: string }) {
  const { guestKey } = useParams()
  const navigate = useNavigate()
  const [params] = useSearchParams()
  // The answers from the home page, if the visitor comes from there
  const [wanted] = useState(() => (guestKey ? null : readPlanLink(params)))
  const [earlier] = useState(() => (guestKey ? null : lastGuestPlan()))
  const [guest, setGuest] = useState<GuestPlan | null>(null)
  const [mode, setMode] = useState<PlanMode>('form')
  const [loadError, setLoadError] = useState<{ text: string; isGone: boolean } | null>(null)
  const planner = useLoad(loadStatus)
  const planning = usePlanning()
  const shown = useRef('')
  const hasStarted = useRef(false)

  useEffect(() => {
    // The plan this page just made is already on screen.
    if (!guestKey || shown.current === guestKey) return
    let cancelled = false
    getGuestPlan(guestKey).then(
      (loaded) => {
        if (cancelled) return
        shown.current = guestKey
        setGuest(loaded)
        rememberGuestPlan({ key: guestKey, title: loaded.plan.title })
      },
      (error: unknown) => {
        if (cancelled) return
        const isGone = error instanceof ApiError && error.status === 404
        if (isGone) forgetGuestPlan(guestKey)
        setLoadError({ text: errorText(error), isGone })
      },
    )
    return () => {
      cancelled = true
    }
  }, [guestKey])

  function submitForm(details: PlanRequest) {
    planning.start(
      details,
      async (onStep) => {
        const created = await planAsGuest(details, onStep)
        rememberGuestPlan({ key: created.key, title: created.plan.title })
        return created
      },
      (created) => {
        shown.current = created.key
        setGuest(created)
        navigate(guestPlanPath(created.key), { replace: true, state: { pageKey } })
      },
    )
  }

  const planWanted = useEffectEvent(() => {
    if (hasStarted.current || !wanted || !isComplete(wanted)) return
    hasStarted.current = true
    submitForm(wanted)
  })
  useEffect(() => planWanted(), [])

  if (loadError) {
    return (
      <FullPageMessage
        icon={ClipboardList}
        title={loadError.isGone ? 'This plan is no longer here' : 'We cannot open this plan'}
        text={
          loadError.isGone
            ? 'We keep plans without an account for 7 days. If you saved it, sign in to find it in My trips.'
            : loadError.text
        }
      >
        <Link to="/plan" className={primaryButton}>
          Start a new plan
        </Link>
        <Link to="/login" className={secondaryButton}>
          Sign in
        </Link>
      </FullPageMessage>
    )
  }

  const plan = guest?.plan ?? null
  const note = guest && { key: guest.key, title: guest.plan.title }

  return (
    <Page
      title="Plan a trip"
      text={plan ? undefined : 'From your front door and back. You do not need an account to plan.'}
      actions={
        guest && (
          <Link to="/plan" className={textButton}>
            Start a new plan
          </Link>
        )
      }
    >
      <PlannerLayout
        plan={plan}
        isOpening={Boolean(guestKey) && !guest}
        inProgress={planning.inProgress}
        isChatting={false}
        editor={
          <>
            {planner.data?.aiEnabled && <ModeSwitch mode={mode} onChange={setMode} />}
            {/* Stays in place, so that looking at the chat does not lose the answers. */}
            <div hidden={mode !== 'form'}>
              <PlanForm
                key={guest?.key}
                initial={plan?.request ?? wanted ?? undefined}
                isBusy={planning.inProgress !== null}
                error={planning.error}
                onSubmit={(details) => submitForm(plan ? keepFitting(plan.request, details) : details)}
              />
              <p className="mt-4 text-sm text-slate-600">
                Without an account we keep your plan for 7 days. See our{' '}
                <Link to="/privacy" target="_blank" className={textButton}>
                  privacy policy
                </Link>{' '}
                and{' '}
                <Link to="/terms" target="_blank" className={textButton}>
                  terms of use
                </Link>
                .
              </p>
            </div>
            {mode === 'chat' && (
              <div className="py-4 text-center">
                <MessagesSquare
                  aria-hidden
                  className="mx-auto size-10 text-brand-600"
                  strokeWidth={1.5}
                />
                <p className="mt-3 text-lg font-semibold">Talk about your trip in your own words</p>
                <p className="mt-1 text-slate-600">
                  The chat needs a free account. The form plans the same trips without one.
                </p>
                <Link
                  to="/register"
                  state={note ? backToGuestPlan(note, false) : { from: { pathname: '/plan' } }}
                  className={`${primaryButton} mt-5`}
                >
                  Create a free account
                </Link>
              </div>
            )}
          </>
        }
        aside={
          earlier && (
            <Card title="Your last plan">
              <Link to={guestPlanPath(earlier.key)} className={textButton}>
                {earlier.title}
              </Link>
            </Card>
          )
        }
        action={
          note && (
            <Link to="/register" state={backToGuestPlan(note, true)} className={accentButton}>
              Save this trip
            </Link>
          )
        }
        choices={
          guest
            ? {
                load: () => getGuestOptions(guest.key),
                loadPlaces: () => getGuestPlaces(guest.key),
                save: async (chosen) => {
                  const changed = await chooseAsGuest(guest.key, chosen)
                  setGuest(changed)
                  return changed.plan
                },
              }
            : undefined
        }
        actionNote="Save it with a free account. Without one, we keep it for 7 days."
      />
    </Page>
  )
}

export default GuestPlanner
