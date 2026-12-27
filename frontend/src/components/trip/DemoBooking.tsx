import { useCallback, useEffect, useRef, useState } from 'react'

import { useAuth } from '../../context/AuthContext'
import { useAction } from '../../hooks/useAction'
import { useLoad } from '../../hooks/useLoad'
import { money, shortDate, time } from '../../lib/format'
import { payWithRazorpay } from '../../lib/razorpay'
import { refreshPrices } from '../../services/planningService'
import {
  cancelCheckout,
  confirmPayment,
  getBooking,
  startCheckout,
} from '../../services/tripDetailsService'
import type { Checkout, CheckoutStatus } from '../../types/trip-details'
import ConfirmDialog from '../ui/ConfirmDialog'
import {
  Card,
  Hint,
  primaryButton,
  Problem,
  secondaryButton,
} from '../ui/basics'
import { iconFor } from './icons'

const STATUS: Record<CheckoutStatus, [string, string]> = {
  PENDING_PAYMENT: ['Waiting for payment', 'bg-amber-50 text-amber-900'],
  EXPIRED: ['The time to pay ran out', 'bg-slate-100 text-slate-700'],
  PAID: ['Payment received, booking now', 'bg-sky-50 text-sky-900'],
  BOOKING: ['Booking everything', 'bg-sky-50 text-sky-900'],
  CONFIRMED: ['Everything is booked', 'bg-emerald-50 text-emerald-900'],
  COMPENSATING: ['Undoing the bookings', 'bg-amber-50 text-amber-900'],
  REFUNDED: ['Not booked, payment refunded', 'bg-red-50 text-red-900'],
  CANCELLING: ['Cancelling your bookings', 'bg-amber-50 text-amber-900'],
  CANCELLED: ['Cancelled and refunded', 'bg-slate-100 text-slate-700'],
}

const WORKING: CheckoutStatus[] = ['PAID', 'BOOKING', 'COMPENSATING', 'CANCELLING']
const CAN_BOOK: CheckoutStatus[] = ['PENDING_PAYMENT', 'EXPIRED', 'REFUNDED', 'CANCELLED']

const BOOKING_STATUS = {
  PENDING: 'Waiting',
  BOOKED: 'Booked',
  FAILED: 'Not available',
  CANCELLED: 'Cancelled',
}

interface DemoBookingProps {
  tripId: number
  onStatusChange: () => void
}

/** One test payment for everything, with simulated providers. Hidden unless the server allows it. */
function DemoBooking({ tripId, onStatusChange }: DemoBookingProps) {
  const token = useAuth().token ?? ''
  const load = useCallback(() => getBooking(tripId, token), [tripId, token])
  const { data, error, reload } = useLoad(load)
  const action = useAction()
  const [demoCheckout, setDemoCheckout] = useState<Checkout | null>(null)
  const [isCancelOpen, setIsCancelOpen] = useState(false)
  // The same key for every retry, so a double click cannot start two checkouts.
  const idempotencyKey = useRef(crypto.randomUUID())

  const checkout = data?.checkout ?? null
  const status = checkout?.status
  const isWorking = checkout !== null && WORKING.includes(checkout.status)

  useEffect(() => {
    if (!isWorking) return
    const timer = setInterval(reload, 1500)
    return () => clearInterval(timer)
  }, [isWorking, reload])

  useEffect(() => {
    if (status) onStatusChange()
  }, [status, onStatusChange])

  // An open or finished demo booking stays visible, so that it can still be cancelled.
  if (!data || (!data.demoBooking && (!checkout || checkout.status === 'EXPIRED'))) return null

  function pay() {
    void action.run(async () => {
      const started = await startCheckout(tripId, idempotencyKey.current, token)
      if (started.status !== 'PENDING_PAYMENT') {
        // That key belongs to a finished checkout, so the next try needs a new one.
        idempotencyKey.current = crypto.randomUUID()
        reload()
        return
      }
      if (started.gateway === 'DEMO') {
        setDemoCheckout(started)
        return
      }
      const payment = await payWithRazorpay(started)
      if (payment) {
        await confirmPayment(started.id, payment, token)
        idempotencyKey.current = crypto.randomUUID()
      }
      reload()
    })
  }

  function payDemo() {
    void action.run(async () => {
      if (!demoCheckout) return
      await confirmPayment(
        demoCheckout.id,
        { paymentId: `demo_pay_${crypto.randomUUID()}` },
        token,
      )
      idempotencyKey.current = crypto.randomUUID()
      setDemoCheckout(null)
      reload()
    })
  }

  function refresh() {
    void action.run(async () => {
      await refreshPrices(tripId, token)
      idempotencyKey.current = crypto.randomUUID()
      reload()
    })
  }

  function cancel() {
    void action.run(async () => {
      if (!checkout) return
      await cancelCheckout(checkout.id, token)
      setIsCancelOpen(false)
      reload()
    })
  }

  const canBook =
    data.demoBooking && (!checkout || CAN_BOOK.includes(checkout.status))
  const showsBookings = checkout !== null && !['PENDING_PAYMENT', 'EXPIRED'].includes(checkout.status)

  return (
    <section
      aria-label="Demo booking"
      className="space-y-5 rounded-3xl border-2 border-dashed border-violet-300 bg-violet-50 p-4 sm:p-6"
    >
      <div>
        <h2 className="text-lg font-bold text-violet-950">Demo: book everything with one payment</h2>
        <p className="mt-1 text-sm text-violet-900">
          This shows how TripPilot could book a whole trip at once. Nothing here is real: no
          money is taken, and you get no ticket or room.
        </p>
      </div>
      {checkout && (
        <div role="status" className={`rounded-2xl p-4 ${STATUS[checkout.status][1]}`}>
          <p className={`font-semibold ${isWorking ? 'animate-pulse' : ''}`}>
            {STATUS[checkout.status][0]}
          </p>
          {checkout.failureReason && (
            <p className="mt-1 text-sm">{checkout.failureReason}</p>
          )}
        </div>
      )}
      <Problem text={action.error ?? error} />

      {showsBookings && checkout && (
        <Card title="Your bookings">
          <ul className="divide-y divide-slate-100">
            {checkout.bookings.map((booking) => (
              <li key={booking.id} className="flex items-start gap-3 py-3 text-sm">
                <span aria-hidden>{iconFor(booking.type)}</span>
                <div className="min-w-0 flex-1">
                  <p className="font-medium text-slate-900">{booking.title}</p>
                  <p className="text-slate-500">
                    {booking.startsAt &&
                      `${shortDate(booking.startsAt)}, ${time(booking.startsAt)}`}
                    {booking.reference && ` · ${booking.reference}`}
                  </p>
                </div>
                <span
                  className={`shrink-0 font-medium ${
                    booking.status === 'BOOKED'
                      ? 'text-emerald-700'
                      : booking.status === 'FAILED'
                        ? 'text-red-600'
                        : 'text-slate-500'
                  }`}
                >
                  {BOOKING_STATUS[booking.status]}
                </span>
              </li>
            ))}
          </ul>
          <p className="mt-4 text-right font-semibold text-slate-900">
            {checkout.refunded ? 'Refunded' : 'Paid'}: {money(checkout.total)}
          </p>
          {checkout.status === 'CONFIRMED' && (
            <button
              type="button"
              className={`${secondaryButton} mt-3`}
              onClick={() => setIsCancelOpen(true)}
            >
              Cancel all bookings
            </button>
          )}
        </Card>
      )}

      {canBook && data.offers.length === 0 && (
        <Card>
          <Hint>There is nothing to book for this trip.</Hint>
        </Card>
      )}

      {canBook && data.offers.length > 0 && (
        <Card title="Demo prices">
          <ul className="divide-y divide-slate-100">
            {data.offers.map((offer) => (
              <li key={offer.id} className="flex items-start gap-3 py-3 text-sm">
                <span aria-hidden>{iconFor(offer.type)}</span>
                <div className="min-w-0 flex-1">
                  <p className="font-medium text-slate-900">{offer.title}</p>
                  <p className="text-slate-500">
                    {offer.startsAt &&
                      `${shortDate(offer.startsAt)}, ${time(offer.startsAt)}`}
                  </p>
                </div>
                <span className="shrink-0 text-slate-700">
                  {offer.price > 0 ? money(offer.price) : 'Free'}
                </span>
              </li>
            ))}
          </ul>
          <div className="mt-4 flex flex-wrap items-center justify-between gap-3 border-t border-slate-100 pt-4">
            <p className="text-lg font-bold text-slate-900">{money(data.total)}</p>
            {data.pricesExpired ? (
              <button
                type="button"
                className={primaryButton}
                disabled={action.isBusy}
                onClick={refresh}
              >
                {action.isBusy ? 'Checking prices...' : 'Prices expired. Get new ones'}
              </button>
            ) : (
              <button
                type="button"
                className={primaryButton}
                disabled={action.isBusy}
                onClick={pay}
              >
                {action.isBusy ? 'One moment...' : 'Try the demo payment'}
              </button>
            )}
          </div>
          <p className="mt-3 text-xs text-slate-500">
            Test payment with simulated providers. Food and entry fees are paid on the
            spot.
          </p>
        </Card>
      )}

      <ConfirmDialog
        isOpen={demoCheckout !== null}
        title="Demo payment"
        description={`Pay ${money(demoCheckout?.total ?? 0)} for all bookings? This is a demo, so no money is charged.`}
        confirmLabel="Pay"
        isDestructive={false}
        isLoading={action.isBusy}
        error={action.error}
        onConfirm={payDemo}
        onCancel={() => setDemoCheckout(null)}
      />
      <ConfirmDialog
        isOpen={isCancelOpen}
        title="Cancel all bookings?"
        description="Everything booked for this trip will be cancelled and the payment refunded."
        confirmLabel="Cancel bookings"
        isLoading={action.isBusy}
        error={action.error}
        onConfirm={cancel}
        onCancel={() => setIsCancelOpen(false)}
      />
    </section>
  )
}

export default DemoBooking
