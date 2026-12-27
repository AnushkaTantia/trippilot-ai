import { useCallback, useEffect, useEffectEvent, useRef, useState } from 'react'
import { ClipboardList, Route } from 'lucide-react'
import { Link, useLocation, useNavigate, useParams, useSearchParams } from 'react-router-dom'

import PlanChat from '../components/planning/PlanChat'
import PlanForm from '../components/planning/PlanForm'
import PlanView from '../components/planning/PlanView'
import FullPageMessage from '../components/common/FullPageMessage'
import {
  accentButton,
  Card,
  EmptyState,
  Hint,
  Loading,
  Notice,
  Page,
  primaryButton,
  Problem,
  textButton,
} from '../components/ui/basics'
import { useAuth } from '../context/AuthContext'
import { useAction } from '../hooks/useAction'
import { useLoad } from '../hooks/useLoad'
import { ApiError } from '../lib/api'
import { errorText } from '../lib/format'
import { isComplete, readPlanLink } from '../lib/planLink'
import {
  approvePlan,
  getPlannerStatus,
  getSession,
  getSessions,
  planFromForm,
  sendMessage,
  startSession,
} from '../services/planningService'
import type { PlanningSession, PlanRequest } from '../types/planning'

const EMPTY: PlanningSession = {
  id: 0,
  title: '',
  tripId: null,
  messages: [],
  plan: null,
}

function Planner({ pageKey }: { pageKey: string }) {
  const { sessionId } = useParams()
  const token = useAuth().token ?? ''
  const navigate = useNavigate()

  const [session, setSession] = useState<PlanningSession>(EMPTY)
  const [params] = useSearchParams()
  // The answers from the home page, if the visitor comes from there
  const [wanted] = useState(() => (sessionId ? null : readPlanLink(params)))
  const [mode, setMode] = useState<'chat' | 'form' | null>(wanted ? 'form' : null)
  const [status, setStatus] = useState<string | null>(null)
  const [chatError, setChatError] = useState<string | null>(null)
  const [loadError, setLoadError] = useState<string | null>(null)
  const planning = useAction()
  const approving = useAction()
  const request = useRef<AbortController | null>(null)
  const shown = useRef(0)
  const planArea = useRef<HTMLDivElement>(null)
  const hasStarted = useRef(false)

  const loadStatus = useCallback(() => getPlannerStatus(token), [token])
  const loadSessions = useCallback(() => getSessions(token), [token])
  const planner = useLoad(loadStatus)
  const previous = useLoad(loadSessions)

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
    void planning.run(async () => {
      const created = await planFromForm(details, token)
      shown.current = created.id
      setSession(created)
      navigate(`/plan/${created.id}`, { replace: true, state: { pageKey } })
      // On small screens the plan is below the form.
      planArea.current?.scrollIntoView({ behavior: 'smooth', block: 'start' })
    })
  }

  const planWanted = useEffectEvent(() => {
    if (hasStarted.current || !wanted || !isComplete(wanted)) return
    hasStarted.current = true
    submitForm(wanted)
  })
  useEffect(() => planWanted(), [])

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
      text="From your front door and back. Nothing is booked until you book it yourself."
      actions={
        session.id > 0 && (
          <Link to="/plan" className={textButton}>
            Start a new plan
          </Link>
        )
      }
    >
      <div className="grid items-start gap-6 lg:grid-cols-[minmax(0,5fr)_minmax(0,7fr)]">
        <div className="space-y-6">
          <Card title={plan ? 'Change this plan' : undefined}>
            <div className="mb-6 grid grid-cols-2 gap-1 rounded-xl bg-slate-100 p-1">
              {(['form', 'chat'] as const).map((name) => (
                <button
                  key={name}
                  type="button"
                  aria-pressed={activeMode === name}
                  onClick={() => setMode(name)}
                  className={`min-h-11 rounded-lg px-3 text-base font-semibold ${
                    activeMode === name
                      ? 'bg-white text-brand-800 shadow-sm'
                      : 'text-slate-600 hover:text-slate-900'
                  }`}
                >
                  {name === 'chat' ? 'Chat with AI' : 'Fill in a form'}
                </button>
              ))}
            </div>

            {activeMode === 'form' && (
              <PlanForm
                key={session.id}
                initial={plan?.request ?? wanted ?? undefined}
                isBusy={planning.isBusy}
                error={planning.error}
                onSubmit={submitForm}
              />
            )}
            {activeMode === 'chat' && planner.data && !aiEnabled && (
              <Hint>
                The AI chat is switched off right now. The form plans the same trips.
              </Hint>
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
            {activeMode === null && <Hint>One moment...</Hint>}
          </Card>

          {!sessionId && previous.data && previous.data.length > 0 && (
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
        </div>

        {/* On a phone a finished plan is more important than the form. */}
        <div
          ref={planArea}
          className={`scroll-mt-24 space-y-5 ${plan ? 'order-first lg:order-none' : ''}`}
        >
          {(planning.isBusy || isOpening) && (
            <>
              <p role="status" className="text-lg text-slate-700">
                {isOpening
                  ? 'Opening your plan...'
                  : 'Comparing trains, flights, hotels and routes. This can take a minute.'}
              </p>
              <Loading cards={2} />
            </>
          )}
          {!plan && !planning.isBusy && !isOpening && (
            <EmptyState
              icon={Route}
              title="Your plan appears here"
              text="Every day with times, places and costs. You can change it as often as you like."
            />
          )}
          {plan && !planning.isBusy && !session.tripId && (
            <div className="flex flex-wrap items-center justify-between gap-4 rounded-2xl bg-brand-900 p-5 text-white">
              <p className="text-lg font-medium">Happy with this plan?</p>
              <button
                type="button"
                className={accentButton}
                disabled={approving.isBusy || status !== null}
                onClick={approve}
              >
                {approving.isBusy ? 'Saving...' : 'Approve and save'}
              </button>
            </div>
          )}
          {plan && session.tripId && (
            <Notice tone="success">
              This plan is saved.{' '}
              <Link className="font-semibold underline" to={`/trips/${session.tripId}`}>
                Open the trip
              </Link>
            </Notice>
          )}
          <Problem text={approving.error} />
          {plan && !planning.isBusy && <PlanView plan={plan} />}
        </div>
      </div>
    </Page>
  )
}

/**
 * Every visit starts with a clean page, except when the page itself moves from /plan to /plan/{id}:
 * a reply may still be arriving then, so the same page must stay.
 */
function PlanTripPage() {
  const location = useLocation()
  const state = location.state as { pageKey?: string } | null
  const pageKey = state?.pageKey ?? location.key

  return <Planner key={pageKey} pageKey={pageKey} />
}

export default PlanTripPage
