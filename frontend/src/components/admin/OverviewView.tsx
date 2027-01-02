import { useCallback } from 'react'
import { Link } from 'react-router-dom'

import { useAuth } from '../../context/AuthContext'
import { useLoad } from '../../hooks/useLoad'
import { getOverview } from '../../services/adminService'
import { Card, Loading, Page, Problem, secondaryButton } from '../ui/basics'
import { Alarms, State } from './parts'
import RequestChart from './RequestChart'

interface TileProps {
  label: string
  value: number
  text?: string
  to?: string
}

function Tile({ label, value, text, to }: TileProps) {
  const content = (
    <>
      <span className="block text-slate-600">{label}</span>
      <span className="block text-3xl font-bold text-slate-900">{value.toLocaleString('en-IN')}</span>
      {text && <span className="block text-sm text-slate-600">{text}</span>}
    </>
  )
  const look = 'rounded-2xl border border-slate-200 bg-white p-4'
  return to ? (
    <Link to={to} className={`${look} hover:border-brand-600`}>
      {content}
    </Link>
  ) : (
    <div className={look}>{content}</div>
  )
}

function OverviewView() {
  const token = useAuth().token ?? ''
  const load = useCallback(() => getOverview(token), [token])
  const { data, error, reload } = useLoad(load)
  const numbers = data?.numbers

  return (
    <Page
      title="How TripPilot is doing"
      actions={
        <button type="button" className={secondaryButton} onClick={reload}>
          Load again
        </button>
      }
    >
      <Problem text={error} onRetry={reload} />
      {!data && !error && <Loading cards={3} />}
      {data && numbers && (
        <div className="space-y-5">
          <Card title="Right now">
            <Alarms alarms={data.alarms} />
          </Card>
          <div className="grid grid-cols-[repeat(auto-fit,minmax(min(100%,11rem),1fr))] gap-3">
            <Tile label="Open messages" value={numbers.openMessages} to="/admin/messages" />
            <Tile label="Mistakes to repair" value={numbers.openMistakes} to="/admin/problems" />
            <Tile label="Stuck payments" value={numbers.stuckPayments} to="/admin/problems" />
            <Tile label="Accounts" value={numbers.people} text={`${numbers.newPeople} new in 7 days`} />
            <Tile label="Trips" value={numbers.trips} text={`${numbers.newTrips} new in 7 days`} />
            <Tile label="Plans of visitors" value={numbers.visitorPlans} text="Without an account, kept 7 days" />
            <Tile label="Bookings ticked off" value={numbers.ownBookings} text="Made on other websites" />
            <Tile label="AI tokens today" value={numbers.aiTokensToday} text="Since midnight UTC" />
          </div>
          <div className="grid grid-cols-[minmax(0,1fr)] items-start gap-5 lg:grid-cols-[minmax(0,2fr)_minmax(0,1fr)]">
            <Card title="Requests in the last 24 hours">
              <RequestChart hours={data.hours} />
            </Card>
            <Card title="Parts of TripPilot">
              <ul className="divide-y divide-slate-100">
                {data.parts.map((part) => (
                  <li key={part.name} className="py-2.5">
                    <div className="flex flex-wrap items-center justify-between gap-x-3">
                      <span className="font-medium text-slate-900">{part.name}</span>
                      <State state={part.state} />
                    </div>
                    <p className="text-sm text-slate-600">{part.text}</p>
                  </li>
                ))}
              </ul>
            </Card>
          </div>
        </div>
      )}
    </Page>
  )
}

export default OverviewView
