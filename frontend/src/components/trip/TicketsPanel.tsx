import { Check, Printer, Ticket } from 'lucide-react'
import { useCallback } from 'react'
import { Link } from 'react-router-dom'

import { useAuth } from '../../context/AuthContext'
import { useLoad } from '../../hooks/useLoad'
import { shortDate, time } from '../../lib/format'
import { getTicketFiles } from '../../services/ticketService'
import { getOwnBookings } from '../../services/tripDetailsService'
import type { OwnBooking } from '../../types/trip-details'
import {
  accentButton,
  Card,
  EmptyState,
  Loading,
  Notice,
  primaryButton,
  Problem,
} from '../ui/basics'
import { TypeIcon } from './icons'
import TicketFiles from './TicketFiles'

interface TicketsPanelProps {
  tripId: number
  isOwner: boolean
  onBook: () => void
}

/** Everything to show on the way: booking numbers and the tickets themselves, in the order of the trip. */
function TicketsPanel({ tripId, isOwner, onBook }: TicketsPanelProps) {
  const token = useAuth().token ?? ''
  const load = useCallback(async () => {
    const [list, files] = await Promise.all([
      getOwnBookings(tripId, token),
      getTicketFiles(tripId, token),
    ])
    const planned = list.toBook.flatMap(({ booking }) => (booking ? [booking] : []))
    const bookings: OwnBooking[] = [...planned, ...list.notInPlan].sort((a, b) =>
      a.startsAt.localeCompare(b.startsAt),
    )
    return { bookings, files }
  }, [tripId, token])
  const { data, error, reload } = useLoad(load)

  if (!data) return error ? <Problem text={error} onRetry={reload} /> : <Loading cards={2} />

  const { bookings, files } = data
  const known = new Set(bookings.map(({ id }) => id))
  const others = files.filter(({ bookingId }) => bookingId === null || !known.has(bookingId))

  return (
    <div className="space-y-6">
      <section className="rounded-2xl bg-brand-900 p-5 text-white sm:p-6">
        <h2 className="text-2xl font-bold">All your tickets in one place</h2>
        <p className="mt-2 max-w-3xl text-white/90">
          Add the ticket or voucher that you got from the website where you booked: the PDF, a photo or a
          screenshot. Everybody on the trip can open it. Before you leave, save it on your phone too, because
          there is not always internet on the way.
        </p>
        <Link to={`/trips/${tripId}/sheet`} className={`${accentButton} mt-4`}>
          <Printer aria-hidden className="size-5" />
          Print the trip sheet
        </Link>
      </section>
      <Problem text={error} />

      {bookings.length === 0 ? (
        <EmptyState
          icon={Ticket}
          title="Nothing booked yet"
          text="Tick off what you have booked. Then its ticket gets a place here."
        >
          <button type="button" onClick={onBook} className={primaryButton}>
            What to book
          </button>
        </EmptyState>
      ) : (
        <ul className="space-y-4">
          {bookings.map((booking) => {
            const own = files.filter(({ bookingId }) => bookingId === booking.id)
            return (
              <li key={booking.id} className="rounded-2xl border border-slate-200 bg-white p-5 sm:p-6">
                <div className="mb-4 flex items-start gap-4">
                  <TypeIcon type={booking.type} isLarge />
                  <div className="min-w-0 flex-1">
                    <h3 className="text-lg font-semibold text-slate-900">{booking.title}</h3>
                    <p className="text-slate-600">
                      {shortDate(booking.startsAt)}
                      {booking.type !== 'HOTEL' && `, around ${time(booking.startsAt)}`}
                    </p>
                    {booking.reference && (
                      <p className="mt-1 text-slate-900">
                        {booking.type === 'TRAIN' ? 'PNR' : 'Booking number'}{' '}
                        <strong className="select-all break-all">{booking.reference}</strong>
                      </p>
                    )}
                    {booking.ticketStatus === 'WAITING' && (
                      <p className="mt-1 font-semibold text-red-800">On the waiting list: not valid for travel yet</p>
                    )}
                  </div>
                  {own.length > 0 && (
                    <Check aria-label="The ticket is here" className="size-6 shrink-0 text-emerald-700" />
                  )}
                </div>
                <TicketFiles
                  tripId={tripId}
                  bookingId={booking.id}
                  files={own}
                  isOwner={isOwner}
                  addLabel={own.length > 0 ? 'Add another file' : 'Add the ticket'}
                  onChange={reload}
                />
              </li>
            )
          })}
        </ul>
      )}

      <Card title="Other papers">
        <p className="-mt-2 mb-4 text-slate-600">
          For example a travel insurance, an entry ticket or the parking of your car.
        </p>
        <TicketFiles
          tripId={tripId}
          bookingId={null}
          files={others}
          isOwner={isOwner}
          addLabel="Add a file"
          onChange={reload}
        />
      </Card>

      <Notice tone="info">
        Please do not add pictures of Aadhaar cards, passports or bank cards. Nobody needs them here, and
        everybody on the trip could see them.
      </Notice>
    </div>
  )
}

export default TicketsPanel
