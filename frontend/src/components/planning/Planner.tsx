import { ClipboardList } from 'lucide-react'
import { useCallback, useEffect, useEffectEvent, useRef, useState } from 'react'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom'

import GuestPlanOffer from './GuestPlanOffer'
import ModeSwitch, { type PlanMode } from './ModeSwitch'
import PlanChat from './PlanChat'
import PlanForm from './PlanForm'
import PlannerLayout from './PlannerLayout'
import FullPageMessage from '../common/FullPageMessage'
import {
  accentButton,
  Card,
  Hint,
  Page,
  primaryButton,
  Problem,
  textButton,
} from '../ui/basics'
import { useAuth } from '../../context/AuthContext'
import { useAction } from '../../hooks/useAction'
import { useLoad } from '../../hooks/useLoad'
import { usePlanning } from '../../hooks/usePlanning'
import { ApiError } from '../../lib/api'
import { keepFitting, type ChoiceActions } from '../../lib/choices'
import { errorText } from '../../lib/format'
import { withPreferences } from '../../lib/needs'
import { EMPTY_REQUEST, isComplete, readPlanLink } from '../../lib/planLink'
import {
  approvePlan,
  choose,
  getOptions,
  getPlaces,
  getPlannerStatus,
  getSession,
  getSessions,
  planFromForm,
  sendMessage,
  startSession,
} from '../../services/planningService'
import { getPreferences } from '../../services/tripDetailsService'
import type { PlanningSession, PlanRequest, TripPlan } from '../../types/planning'

const EMPTY: PlanningSession = {
  id: 0,
  title: '',
  tripId: null,
  messages: [],
  plan: null,
}

/** Planning with an account: the AI chat, earlier plans, and saving a plan as a trip. */
function Planner({ pageKey }: { pageKey: string }) {
  const { sessionId } = useParams()
  const token = useAuth().token ?? ''
  const navigate = useNavigate()

  const [session, setSession] = useState<PlanningSession>(EMPTY)
  const [params] = useSearchParams()
  // The answers from the home page, if the visitor comes from there
  const [wanted] = useState(() => (sessionId ? null : readPlanLink(params)))
  const [mode, setMode] = useState<PlanMode | null>(wanted ? 'form' : null)
  const [status, setStatus] = useState<string | null>(null)
  const [chatError, setChatError] = useState<string | null>(null)
  const [loadError, setLoadError] = useState<string | null>(null)
  const planning = usePlanning()
  const approving = useAction()
  const request = useRef<AbortController | null>(null)
  const shown = useRef(0)
  const hasStarted = useRef(false)

  const loadStatus = useCallback(() => getPlannerStatus(token), [token])
  const loadSessions = useCallback(() => getSessions(token), [token])
  const loadPreferences = useCallback(() => getPreferences(token), [token])
  const planner = useLoad(loadStatus)
  const previous = useLoad(loadSessions)
  const preferences = useLoad(loadPreferences)
  // Without the preferences, planning still works.
  const hasPreferences = preferences.data !== null || preferences.error !== null
  const start = preferences.data ? withPreferences(wanted ?? EMPTY_REQUEST, preferences.data) : wanted

  const aiEnabled = planner.data?.aiEnabled ?? false
  // The chat comes first when it works. The form is always there.
  const activeMode = mode ?? (aiEnabled ? 'chat' : planner.data || planner.error ? 'form' : null)

  useEffect(() => {
    const id = Number(sessionId)
    // The conversation this page just started is already on screen.
    if (!sessionId || shown.current === id) return
    let cancelled = false
    getSession(id, token).then(
      (loaded) => {
        if (cancelled) return
        shown.current = id
        setSession(loaded)
      },
      (error: unknown) => {
        if (cancelled) return
        const isMissing = error instanceof ApiError && error.status === 404
        setLoadError(
          isMissing ? 'It may have been deleted, or it belongs to another account.' : errorText(error),
        )
      },
    )
    return () => {
      cancelled = true
    }
  }, [sessionId, token])

  useEffect(() => () => request.current?.abort(), [])

  async function send(text: string) {
    setChatError(null)
    setStatus('Thinking')
    setSession((old) => ({
      ...old,
      messages: [...old.messages, { role: 'USER', content: text }],
    }))

    const controller = new AbortController()
    request.current = controller
    try {
      let id = session.id
      if (!id) {
        const created = await startSession(text, token)
        id = created.id
        shown.current = id
        setSession((old) => ({ ...old, ...created }))
        navigate(`/plan/${id}`, { replace: true, state: { pageKey } })
      }
      await sendMessage(
        id,
        text,
        token,
        {
          onStatus: setStatus,
          onPlan: (plan) => setSession((old) => ({ ...old, plan })),
          onMessage: (content) =>
            setSession((old) => ({
              ...old,
              messages: [...old.messages, { role: 'ASSISTANT', content }],
            })),
        },
        controller.signal,
      )
    } catch (error) {
      if (!controller.signal.aborted) setChatError(errorText(error))
    } finally {
      if (!controller.signal.aborted) setStatus(null)
    }
  }

  function submitForm(details: PlanRequest) {
    planning.start(
      details,
      (onStep) => planFromForm(details, token, onStep),
      (created) => {
        shown.current = created.id
        setSession(created)
        navigate(`/plan/${created.id}`, { replace: true, state: { pageKey } })
      },
    )
  }

  const planWanted = useEffectEvent(() => {
    if (hasStarted.current || !hasPreferences || !wanted || !start || !isComplete(start)) return
    hasStarted.current = true
    submitForm(start)
  })
  useEffect(() => planWanted(), [hasPreferences])

  function approve() {
    void approving.run(async () => {
      const { tripId } = await approvePlan(session.id, token)
      navigate(`/trips/${tripId}`, {
        state: {
          successMessage:
            'Your trip is saved. The Booking tab shows what to book, and where.',
        },
      })
    })
  }

  const { plan } = session

  const choices: ChoiceActions = {
    load: () => getOptions(session.id, token),
    loadPlaces: () => getPlaces(session.id, token),
    save: async (chosen) => {
      const changed = await choose(session.id, chosen, token)
      setSession((old) => (old.id === changed.id ? changed : old))
      return changed.plan as TripPlan
    },
  }

  if (loadError) {
    return (
      <FullPageMessage icon={ClipboardList} title="We cannot open this plan" text={loadError}>
        <Link to="/plan" className={primaryButton}>
          Start a new plan
        </Link>
      </FullPageMessage>
    )
  }

  const isOpening = Boolean(sessionId) && session.id === 0

  return (
    <Page
      title="Plan a trip"
      text={plan ? undefined : 'From your front door and back. Nothing is booked until you book it yourself.'}
      actions={
        session.id > 0 && (
          <Link to="/plan" className={textButton}>
            Start a new plan
          </Link>
        )
      }
    >
      <PlannerLayout
        plan={plan}
        isOpening={isOpening}
        inProgress={planning.inProgress}
        isChatting={activeMode === 'chat' && aiEnabled}
        editor={
          <>
            <ModeSwitch mode={activeMode} onChange={setMode} />
            {activeMode === 'form' && (plan || hasPreferences) && (
              <PlanForm
                key={session.id}
                initial={plan?.request ?? start ?? undefined}
                isBusy={planning.inProgress !== null}
                error={planning.error}
                onSubmit={(details) => submitForm(plan ? keepFitting(plan.request, details) : details)}
              />
            )}
            {activeMode === 'chat' && planner.data && !aiEnabled && (
              <Hint>The AI chat is switched off right now. The form plans the same trips.</Hint>
            )}
            {activeMode === 'chat' && aiEnabled && (
              <PlanChat
                messages={session.messages}
                status={status}
                error={chatError}
                onSend={(text) => void send(text)}
              />
            )}
            {activeMode === 'chat' && <Problem text={planner.error} />}
            {(activeMode === null || (activeMode === 'form' && !plan && !hasPreferences)) && <Hint>One moment...</Hint>}
          </>
        }
        aside={
          <>
            <GuestPlanOffer />
            {previous.data && previous.data.length > 0 && (
              <Card title="Earlier plans">
                <ul className="divide-y divide-slate-100">
                  {previous.data.slice(0, 5).map((item) => (
                    <li key={item.id}>
                      <Link
                        to={item.tripId ? `/trips/${item.tripId}` : `/plan/${item.id}`}
                        className="flex justify-between gap-3 py-2.5 text-slate-800 hover:text-brand-700 hover:underline"
                      >
                        {item.title}
                        {item.tripId && <span className="shrink-0 text-slate-600">Saved</span>}
                      </Link>
                    </li>
                  ))}
                </ul>
              </Card>
            )}
          </>
        }
        action={
          session.tripId ? (
            <Link to={`/trips/${session.tripId}`} className={accentButton}>
              Open the trip
            </Link>
          ) : (
            <button
              type="button"
              className={accentButton}
              disabled={approving.isBusy || status !== null}
              onClick={approve}
            >
              {approving.isBusy ? 'Saving...' : 'Save this trip'}
            </button>
          )
        }
        actionNote={
          session.tripId
            ? 'This plan is saved.'
            : 'Saving books nothing. You can still change everything.'
        }
        choices={session.tripId ? undefined : choices}
        problem={approving.error && <Problem text={approving.error} />}
      />
    </Page>
  )
}

export default Planner
