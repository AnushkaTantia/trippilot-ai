import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom'

import PlanChat from '../components/planning/PlanChat'
import PlanForm from '../components/planning/PlanForm'
import PlanView from '../components/planning/PlanView'
import { Card, Hint, primaryButton, Problem } from '../components/ui/basics'
import { useAuth } from '../context/AuthContext'
import { useAction } from '../hooks/useAction'
import { useLoad } from '../hooks/useLoad'
import { errorText } from '../lib/format'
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
  const [mode, setMode] = useState<'chat' | 'form' | null>(null)
  const [status, setStatus] = useState<string | null>(null)
  const [chatError, setChatError] = useState<string | null>(null)
  const planning = useAction()
  const approving = useAction()
  const request = useRef<AbortController | null>(null)
  const shown = useRef(0)
  const planArea = useRef<HTMLDivElement>(null)

  const loadStatus = useCallback(() => getPlannerStatus(token), [token])
  const loadSessions = useCallback(() => getSessions(token), [token])
  const planner = useLoad(loadStatus)
  const previous = useLoad(loadSessions)

  const aiEnabled = planner.data?.aiEnabled ?? false
  const activeMode = mode ?? (planner.data && !aiEnabled ? 'form' : 'chat')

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
        if (!cancelled) setChatError(errorText(error))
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

  function approve() {
    void approving.run(async () => {
      const { tripId } = await approvePlan(session.id, token)
      navigate(`/trips/${tripId}`, {
        state: {
          successMessage:
            'Your trip is saved. Open the Booking tab to book everything with one payment.',
        },
      })
    })
  }

  const { plan } = session

  return (
    <div className="mx-auto max-w-7xl">
      <div className="mb-6 flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Plan a trip</h1>
          <p className="mt-1 text-sm text-slate-500">
            From your front door and back. Nothing is booked until you approve it.
          </p>
        </div>
        {session.id > 0 && (
          <Link to="/plan" className="text-sm font-semibold text-sky-700">
            Start a new plan
          </Link>
        )}
      </div>

      <div className="grid items-start gap-6 xl:grid-cols-[minmax(0,2fr)_minmax(0,3fr)]">
        <div className="space-y-6 xl:sticky xl:top-24">
          <Card>
            <div className="mb-4 flex gap-1 rounded-lg bg-slate-100 p-1">
              {(['chat', 'form'] as const).map((name) => (
                <button
                  key={name}
                  type="button"
                  aria-pressed={activeMode === name}
                  onClick={() => setMode(name)}
                  className={`flex-1 rounded-md px-3 py-1.5 text-sm font-medium ${
                    activeMode === name
                      ? 'bg-white text-slate-900 shadow-sm'
                      : 'text-slate-500'
                  }`}
                >
                  {name === 'chat' ? 'Chat with AI' : 'Fill in a form'}
                </button>
              ))}
            </div>

            {activeMode === 'form' && (
              <PlanForm
                key={session.id}
                initial={plan?.request}
                isBusy={planning.isBusy}
                error={planning.error}
                onSubmit={submitForm}
              />
            )}
            {activeMode === 'chat' && planner.data && !aiEnabled && (
              <Hint>
                AI chat is not set up on this server. The form plans the same
                door-to-door trips.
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
            {activeMode === 'chat' && !planner.data && (
              <Hint>{planner.error ?? 'Loading...'}</Hint>
            )}
          </Card>

          {!sessionId && previous.data && previous.data.length > 0 && (
            <Card title="Earlier plans">
              <ul className="space-y-2 text-sm">
                {previous.data.slice(0, 5).map((item) => (
                  <li key={item.id}>
                    <Link
                      to={item.tripId ? `/trips/${item.tripId}` : `/plan/${item.id}`}
                      className="text-slate-700 hover:text-sky-700"
                    >
                      {item.title}
                    </Link>
                    {item.tripId && <span className="text-slate-400"> · saved</span>}
                  </li>
                ))}
              </ul>
            </Card>
          )}
        </div>

        <div ref={planArea} className="scroll-mt-24 space-y-5">
          {!plan && (
            <Card>
              <Hint>
                {planning.isBusy
                  ? 'Comparing trains, flights, hotels and routes...'
                  : 'Your plan will appear here.'}
              </Hint>
            </Card>
          )}
          {plan && !session.tripId && (
            <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-sky-200 bg-sky-50 p-4">
              <p className="text-sm text-sky-900">Happy with this plan?</p>
              <button
                type="button"
                className={primaryButton}
                disabled={approving.isBusy || status !== null || planning.isBusy}
                onClick={approve}
              >
                {approving.isBusy ? 'Saving...' : 'Approve and save'}
              </button>
            </div>
          )}
          {plan && session.tripId && (
            <p className="rounded-2xl bg-emerald-50 p-4 text-sm text-emerald-900">
              This plan is saved.{' '}
              <Link className="font-semibold underline" to={`/trips/${session.tripId}`}>
                Open the trip
              </Link>
            </p>
          )}
          <Problem text={approving.error} />
          {plan && <PlanView plan={plan} />}
        </div>
      </div>
    </div>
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
