import { useCallback } from 'react'
import { useParams } from 'react-router-dom'

import PrintPage from '../components/trip/PrintPage'
import TripProblem from '../components/trips/TripProblem'
import { Loading } from '../components/ui/basics'
import { useAuth } from '../context/AuthContext'
import { useLoad } from '../hooks/useLoad'
import { fromUtc, money, shortDate, time } from '../lib/format'
import { getBooking } from '../services/tripDetailsService'
import { getTripById } from '../services/tripService'

const STATUS = {
  PENDING: 'Not booked yet',
  BOOKED: 'Booked',
  FAILED: 'Not available',
  CANCELLING: 'Being cancelled',
  CANCELLED: 'Cancelled',
}

/** Voucher and receipt of demo booking. It says clearly that it is good for nothing. */
function Receipt({ tripId }: { tripId: number }) {
  const token = useAuth().token ?? ''
  const load = useCallback(async () => {
    const [trip, { checkout }] = await Promise.all([getTripById(tripId, token), getBooking(tripId, token)])
    return { trip, checkout }
  }, [tripId, token])
  const { data, error, isMissing, reload } = useLoad(load)

  if (!data) {
    return error ? (
      <TripProblem text={error} isMissing={isMissing} onRetry={reload} />
    ) : (
      <div className="mx-auto max-w-4xl px-4 py-10">
        <Loading />
      </div>
    )
  }

  const { trip, checkout } = data
  if (!checkout || ['PENDING_PAYMENT', 'EXPIRED'].includes(checkout.status)) {
    return <TripProblem text="There is no payment for this trip, so there is no receipt." />
  }

  const taxes = checkout.bookings.reduce((sum, booking) => sum + booking.taxes, 0)
  const sums: [string, number][] = [
    ['Paid', checkout.total],
    ['GST in it, about', taxes],
    ...(checkout.refunded > 0
      ? ([
          ['Paid back', checkout.refunded],
          ['It cost you', checkout.total - checkout.refunded],
        ] as [string, number][])
      : []),
  ]

  return (
    <PrintPage
      title={`Demo receipt ${checkout.id}`}
      back={{ to: `/trips/${tripId}?tab=booking`, label: 'Back to the bookings' }}
    >
      <p className="rounded-xl border-2 border-red-700 p-3 text-center text-lg font-bold text-red-800">
        DEMO: not a ticket, not a tax invoice, no real money
      </p>
      <div className="flex flex-wrap justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Receipt and voucher</h1>
          <p className="text-slate-700">{trip.title}</p>
        </div>
        <dl className="text-sm">
          <div className="flex justify-between gap-4">
            <dt>Number</dt>
            <dd className="font-semibold">DEMO-{checkout.id}</dd>
          </div>
          <div className="flex justify-between gap-4">
            <dt>Date</dt>
            <dd className="font-semibold">{fromUtc(checkout.createdAt)}</dd>
          </div>
        </dl>
      </div>

      <ul className="divide-y divide-slate-200 border-y border-slate-300">
        {checkout.bookings.map((booking) => (
          <li key={booking.id} className="flex break-inside-avoid flex-wrap justify-between gap-x-6 py-3">
            <div className="min-w-0 flex-1 basis-60">
              <p className="font-semibold text-slate-900">{booking.title}</p>
              <p className="text-sm text-slate-700">
                {booking.startsAt && `${shortDate(booking.startsAt)}, ${time(booking.startsAt)}`}
              </p>
              <p className="text-sm break-all text-slate-700">
                {STATUS[booking.status]}
                {booking.reference && `, voucher ${booking.reference}`}
              </p>
            </div>
            <p className="tabular-nums sm:text-right print:text-right">
              {booking.price > 0 ? money(booking.price) : 'Free'}
              {booking.taxes > 0 && (
                <span className="block text-sm text-slate-600">with {money(booking.taxes)} GST</span>
              )}
              {booking.status === 'CANCELLED' && (
                <span className="block text-sm text-slate-600">
                  {money(booking.price - (booking.charge ?? 0))} paid back
                </span>
              )}
            </p>
          </li>
        ))}
      </ul>

      <dl className="ml-auto max-w-xs space-y-1">
        {sums.map(([label, amount]) => (
          <div key={label} className="flex justify-between gap-6">
            <dt>{label}</dt>
            <dd className="font-semibold tabular-nums">{money(amount)}</dd>
          </div>
        ))}
      </dl>
    </PrintPage>
  )
}

function DemoReceiptPage() {
  const { tripId = '' } = useParams()
  return /^\d+$/.test(tripId) ? (
    <Receipt tripId={Number(tripId)} />
  ) : (
    <TripProblem text="The address is not complete. Open the trip from your list." />
  )
}

export default DemoReceiptPage
