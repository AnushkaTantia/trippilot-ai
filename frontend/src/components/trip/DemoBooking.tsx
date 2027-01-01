import { useCallback, useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'

import { useAuth } from '../../context/AuthContext'
import { useAction } from '../../hooks/useAction'
import { useLoad } from '../../hooks/useLoad'
import { money, shortDate, time } from '../../lib/format'
import { payWithRazorpay } from '../../lib/razorpay'
import { refreshPrices } from '../../services/planningService'
import {
  cancelBooking,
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
  textButton,
} from '../ui/basics'
import { TypeIcon } from './icons'

const STATUS: Record<CheckoutStatus, [string, string]> = {
  PENDING_PAYMENT: ['Waiting for payment', 'bg-amber-50 text-amber-900'],
  EXPIRED: ['The time to pay ran out', 'bg-slate-100 text-slate-700'],
  PAID: ['Payment received, booking now', 'bg-brand-50 text-brand-900'],
  BOOKING: ['Booking everything', 'bg-brand-50 text-brand-900'],
  CONFIRMED: ['Everything is booked', 'bg-emerald-50 text-emerald-900'],
  COMPENSATING: ['Undoing the bookings', 'bg-amber-50 text-amber-900'],
  REFUNDED: ['Not booked, payment refunded', 'bg-red-50 text-red-900'],
  CANCELLING: ['Cancelling, and paying back', 'bg-amber-50 text-amber-900'],
  CANCELLED: ['Everything is cancelled', 'bg-slate-100 text-slate-700'],
}

const WORKING: CheckoutStatus[] = ['PAID', 'BOOKING', 'COMPENSATING', 'CANCELLING']
const CAN_BOOK: CheckoutStatus[] = ['PENDING_PAYMENT', 'EXPIRED', 'REFUNDED', 'CANCELLED']

const BOOKING_STATUS = {
  PENDING: 'Waiting',
  BOOKED: 'Booked',
  FAILED: 'Not available',
  CANCELLING: 'Being cancelled',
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
  /** What the user is about to cancel */
  const [unwanted, setUnwanted] = useState<Checkout['bookings']>([])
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
      const [only, ...others] = unwanted
      try {
        await (others.length === 0
          ? cancelBooking(checkout.id, only.id, refund, token)
          : cancelCheckout(checkout.id, refund, token))
        setUnwanted([])
      } finally {
        // Also if the server refuses, because then the charge has changed.
        reload()
      }
    })
  }

  const refund = unwanted.reduce((sum, { cancellation }) => sum + (cancellation?.refund ?? 0), 0)
  const charge = unwanted.reduce((sum, { cancellation }) => sum + (cancellation?.charge ?? 0), 0)
  const active = checkout?.bookings.filter(({ cancellation }) => cancellation) ?? []

  const canBook =
    data.demoBooking && (!checkout || CAN_BOOK.includes(checkout.status))
  const showsBookings = checkout !== null && !['PENDING_PAYMENT', 'EXPIRED'].includes(checkout.status)

  return (
    <section
      aria-label="Demo booking"
      className="space-y-5 rounded-3xl border-2 border-dashed border-violet-300 bg-violet-50 p-4 sm:p-6"
    >
      <div>
        <h2 className="text-xl font-bold text-violet-950">Demo: book everything with one payment</h2>
        <p className="mt-1 text-violet-900">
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
              <li key={booking.id} className="flex items-start gap-3 py-3">
                <TypeIcon type={booking.type} />
                <div className="min-w-0 flex-1">
                  <p className="font-medium text-slate-900">{booking.title}</p>
                  <p className="text-slate-600">
                    {booking.startsAt &&
                      `${shortDate(booking.startsAt)}, ${time(booking.startsAt)}`}
                    {booking.reference && ` · ${booking.reference}`}
                  </p>
                  {booking.price > 0 && (
                    <p className="text-slate-600">
                      {money(booking.price)}
                      {booking.status === 'CANCELLED' &&
                        `, ${money(booking.price - (booking.charge ?? 0))} paid back`}
                    </p>
                  )}
                  {booking.cancellation && active.length > 1 && (
                    <button
                      type="button"
                      className={`${textButton} min-h-9`}
                      disabled={action.isBusy}
                      onClick={() => setUnwanted([booking])}
                    >
                      Cancel this one
                    </button>
                  )}
                </div>
                <span
                  className={`shrink-0 font-medium ${
                    booking.status === 'BOOKED'
                      ? 'text-emerald-700'
                      : booking.status === 'FAILED'
                        ? 'text-red-600'
                        : 'text-slate-600'
                  }`}
                >
                  {BOOKING_STATUS[booking.status]}
                </span>
              </li>
            ))}
          </ul>
          <p className="mt-4 text-right font-semibold text-slate-900">
            Paid: {money(checkout.total)}
            {checkout.refunded > 0 && `, paid back: ${money(checkout.refunded)}`}
          </p>
          <div className="mt-3 flex flex-wrap gap-3">
            <Link to={`/trips/${tripId}/receipt`} className={secondaryButton}>
              Demo receipt
            </Link>
            {active.length > 0 && (
              <button
                type="button"
                className={secondaryButton}
                disabled={action.isBusy}
                onClick={() => setUnwanted(active)}
              >
                {active.length > 1 ? 'Cancel all bookings' : 'Cancel the last booking'}
              </button>
            )}
          </div>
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
              <li key={offer.id} className="flex items-start gap-3 py-3">
                <TypeIcon type={offer.type} />
                <div className="min-w-0 flex-1">
                  <p className="font-medium text-slate-900">{offer.title}</p>
                  <p className="text-slate-600">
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
          <p className="mt-3 text-sm text-slate-600">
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
        isOpen={unwanted.length > 0}
        title={unwanted.length > 1 ? 'Cancel all bookings?' : `Cancel "${unwanted[0]?.title}"?`}
        description={[
          `You get back ${money(refund)}.`,
          charge > 0 ? `Cancelling costs ${money(charge)}.` : 'Cancelling is free.',
          unwanted.length === 1 && unwanted[0].cancellation && `The rule: ${unwanted[0].cancellation.rule}.`,
          unwanted.length === 1 && active.length > 1 && 'Your other bookings stay.',
        ]
          .filter(Boolean)
          .join(' ')}
        confirmLabel={unwanted.length > 1 ? 'Cancel all' : 'Cancel booking'}
        isLoading={action.isBusy}
        error={action.error}
        onConfirm={cancel}
        onCancel={() => {
          action.clearError()
          setUnwanted([])
        }}
      />
    </section>
  )
}

export default DemoBooking
