import { ArrowLeft, FileText, Info, Pencil, Route, Ticket, Trash2, Users, Wallet } from 'lucide-react'
import { useCallback, useState } from 'react'
import { Link, useLocation, useNavigate, useParams, useSearchParams } from 'react-router-dom'

import TripProblem from '../components/trips/TripProblem'
import { TripBadge, TripFacts } from '../components/trips/TripCard'
import BookingPanel from '../components/trip/BookingPanel'
import DetailsPanel from '../components/trip/DetailsPanel'
import PhotoBackdrop from '../components/destinations/PhotoBackdrop'
import DisruptionPanel from '../components/trip/DisruptionPanel'
import ExpensesPanel from '../components/trip/ExpensesPanel'
import GroupPanel from '../components/trip/GroupPanel'
import ItineraryPanel from '../components/trip/ItineraryPanel'
import TicketsPanel from '../components/trip/TicketsPanel'
import Tabs from '../components/trip/Tabs'
import { Loading, Notice } from '../components/ui/basics'
import ConfirmDialog from '../components/ui/ConfirmDialog'
import { useAuth } from '../context/AuthContext'
import { useAction } from '../hooks/useAction'
import { useLoad } from '../hooks/useLoad'
import { usePageTitle } from '../hooks/usePageTitle'
import { getMembers } from '../services/tripDetailsService'
import { findDestination } from '../lib/destinations'
import { deleteTrip, getTripById } from '../services/tripService'

const TABS = [
  { id: 'plan', label: 'Plan', icon: Route },
  { id: 'booking', label: 'Booking', icon: Ticket },
  { id: 'tickets', label: 'Tickets', icon: FileText },
  { id: 'group', label: 'Group', icon: Users },
  { id: 'costs', label: 'Costs', icon: Wallet },
  { id: 'details', label: 'Details', icon: Info },
] as const

interface TripPageState {
  successMessage?: string
  warningMessage?: string
}

const headerButton =
  'inline-flex min-h-11 items-center gap-2 rounded-xl border border-brand-500 px-4 py-2 font-semibold bg-brand-900/80 hover:bg-brand-800'

function TripPage({ tripId }: { tripId: number }) {
  const token = useAuth().token ?? ''
  const navigate = useNavigate()
  const message = useLocation().state as TripPageState | null
  const [params, setParams] = useSearchParams()
  const tab = TABS.find((item) => item.id === params.get('tab'))?.id ?? 'plan'
  const [planVersion, setPlanVersion] = useState(0)
  const [isDeleteOpen, setIsDeleteOpen] = useState(false)
  const deleting = useAction()

  const loadTrip = useCallback(() => getTripById(tripId, token), [tripId, token])
  const loadMembers = useCallback(() => getMembers(tripId, token), [tripId, token])
  const { data: trip, error, isMissing, reload } = useLoad(loadTrip)
  const members = useLoad(loadMembers)
  const role = members.data?.find((member) => member.you)?.role
  const canEdit = role === 'OWNER' || role === 'EDITOR'
  usePageTitle(trip?.title ?? 'Your trip')

  // An error while a trip is on screen came from a refresh; the old details are still good.
  if (!trip) {
    return error ? (
      <TripProblem text={error} isMissing={isMissing} onRetry={reload} />
    ) : (
      <div className="mx-auto max-w-6xl px-4 py-10 sm:px-6">
        <Loading cards={3} />
      </div>
    )
  }

  const destination = findDestination(trip.destination)

  function remove() {
    void deleting.run(async () => {
      await deleteTrip(tripId, token)
      navigate('/trips', { replace: true })
    })
  }

  return (
    <>
      <header className="relative bg-brand-900 text-white">
        {destination && <PhotoBackdrop destination={destination} />}
        <div
          className={`relative mx-auto max-w-6xl px-4 pb-9 pt-6 sm:px-6 ${destination ? 'lg:pt-10' : ''}`}
        >
          <Link
            to="/trips"
            className="inline-flex items-center gap-1.5 rounded text-sm font-semibold text-brand-100 hover:text-white hover:underline"
          >
            <ArrowLeft aria-hidden className="size-4" />
            My trips
          </Link>
          <div className="mt-5 flex flex-wrap items-end justify-between gap-6">
            <div className="min-w-0">
              <TripBadge trip={trip} />
              <h1 className="mt-3 text-3xl font-bold tracking-tight sm:text-4xl">{trip.title}</h1>
              <div className="mt-3 text-lg text-brand-100">
                <TripFacts trip={trip} />
              </div>
            </div>
            <div className="flex flex-wrap gap-3">
              {canEdit && (
                <Link to={`/trips/${tripId}/edit`} className={headerButton}>
                  <Pencil aria-hidden className="size-4.5" />
                  Edit
                </Link>
              )}
              {role === 'OWNER' && (
                <button type="button" onClick={() => setIsDeleteOpen(true)} className={headerButton}>
                  <Trash2 aria-hidden className="size-4.5" />
                  Delete
                </button>
              )}
            </div>
          </div>
        </div>
      </header>

      <div className="mx-auto max-w-6xl space-y-6 px-4 py-6 sm:px-6">
        {message?.successMessage && <Notice tone="success">{message.successMessage}</Notice>}
        {message?.warningMessage && <Notice tone="warning">{message.warningMessage}</Notice>}
        <DisruptionPanel
          tripId={tripId}
          onChange={() => setPlanVersion((version) => version + 1)}
        />

        <Tabs
          label="Parts of this trip"
          items={TABS}
          active={tab}
          onChange={(id) => setParams({ tab: id }, { replace: true })}
        />
        <div id="tab-content" role="tabpanel" aria-labelledby={`tab-${tab}`}>
          {tab === 'plan' && (
            <ItineraryPanel
              key={planVersion}
              trip={trip}
              canEdit={canEdit}
              onBook={() => setParams({ tab: 'booking' })}
            />
          )}
          {tab === 'booking' && (
            <BookingPanel
              key={planVersion}
              tripId={tripId}
              canEdit={canEdit}
              onStatusChange={reload}
            />
          )}
          {tab === 'tickets' && (
            <TicketsPanel
              tripId={tripId}
              isOwner={role === 'OWNER'}
              onBook={() => setParams({ tab: 'booking' })}
            />
          )}
          {tab === 'group' && <GroupPanel tripId={tripId} />}
          {tab === 'costs' && <ExpensesPanel tripId={tripId} />}
          {tab === 'details' && <DetailsPanel trip={trip} canEdit={canEdit} />}
        </div>
      </div>

      <ConfirmDialog
        isOpen={isDeleteOpen}
        title="Delete this trip?"
        description={`"${trip.title}" will be gone for everyone in the group. This cannot be undone. Tickets and rooms you booked on other websites stay booked.`}
        confirmLabel="Delete trip"
        busyLabel="Deleting..."
        isLoading={deleting.isBusy}
        error={deleting.error}
        onConfirm={remove}
        onCancel={() => setIsDeleteOpen(false)}
      />
    </>
  )
}

function TripDetailsPage() {
  const { tripId = '' } = useParams()
  return /^\d+$/.test(tripId) ? (
    <TripPage key={tripId} tripId={Number(tripId)} />
  ) : (
    <TripProblem text="The address is not complete. Open the trip from your list." />
  )
}

export default TripDetailsPage
