import { useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'

import { useAuth } from '../../context/AuthContext'
import { useAction } from '../../hooks/useAction'
import { money, shortDate, time } from '../../lib/format'
import { cancelOwnBooking } from '../../services/tripDetailsService'
import type { Cancellation, OwnBooking } from '../../types/trip-details'
import { inputClass, labelClass, primaryButton, Problem, secondaryButton, textButton } from '../ui/basics'

/** What usually comes back. Only the website where people booked knows it exactly. */
const RULES: Record<string, string> = {
  TRAIN:
    'The railway keeps a fixed charge for each traveller until 72 hours before the train leaves, then a quarter of the fare, and half of it in the last 24 hours. In the last 8 hours nothing comes back. Tatkal tickets give nothing back at all.',
  FLIGHT:
    'It depends on your fare. Taxes and airport fees always come back, also from cheap tickets. In the first 48 hours after booking on the airline’s own website, cancelling is free if the flight is at least 7 days away.',
  HOTEL: 'Look for “free cancellation until” in your booking. After that day, the first night or everything is lost.',
  BUS: 'Every bus company has its own table: the closer to the journey, the less you get back.',
  CAB: 'Usually free until some hours before the ride. Look in your booking.',
}

interface CancellingProps {
  tripId: number
  type: string
  booking: OwnBooking
  /** Null if only the company knows it */
  cancellation: Cancellation | null
  onChange: () => void
}

/** For one booking that was made elsewhere: what the rules say, and how to take it off the list. */
function Cancelling({ tripId, type, booking, cancellation, onChange }: CancellingProps) {
  const token = useAuth().token ?? ''
  const action = useAction()
  const [isDone, setIsDone] = useState(false)

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const refund = Number(new FormData(event.currentTarget).get('refund') ?? 0)
    void action.run(async () => {
      await cancelOwnBooking(tripId, booking.id, refund, token)
      onChange()
    })
  }

  return (
    <details className="mt-4 rounded-xl border border-slate-200 bg-white px-4 py-3">
      <summary className="cursor-pointer font-medium text-slate-800">Do you have to cancel?</summary>
      <div className="mt-3 space-y-3 text-slate-700">
        {cancellation && (
          <p className="rounded-xl bg-accent-50 px-4 py-3 text-amber-950">
            If you cancel now, you get back about <strong>{money(cancellation.refund)}</strong> and lose about{' '}
            {money(cancellation.charge)}
            {cancellation.until && `. This stays so until ${shortDate(cancellation.until)}, ${time(cancellation.until)}`}. The fee for booking online does
            not come back.
          </p>
        )}
        <p>{RULES[type]}</p>
        <p>
          Cancel on the website where you booked. You see there what you really get back, before you confirm.{' '}
          <Link to="/cancellations" className={textButton}>
            More about refunds
          </Link>
        </p>
        {!isDone ? (
          <button type="button" className={secondaryButton} onClick={() => setIsDone(true)}>
            I have cancelled it there
          </button>
        ) : (
          <form onSubmit={submit} className="space-y-3 border-t border-slate-100 pt-3">
            {booking.amount != null && (
              <label className={labelClass}>
                How much of the {money(booking.amount)} do you get back, in ₹?
                <input
                  name="refund"
                  type="number"
                  inputMode="decimal"
                  required
                  min="0"
                  max={booking.amount}
                  step="0.01"
                  defaultValue={cancellation?.refund}
                  className={`${inputClass} mt-1.5 block sm:max-w-60`}
                />
                <span className="mt-1.5 block text-sm font-normal text-slate-600">
                  The rest stays in the costs of the group.
                </span>
              </label>
            )}
            <p className="text-sm text-slate-600">
              Then it is off your list and you can book something else. If you added the ticket here, you find it
              under “Other papers”.
            </p>
            <div className="flex flex-wrap gap-3">
              <button type="submit" className={primaryButton} disabled={action.isBusy}>
                {action.isBusy ? 'Saving...' : 'Take it off the list'}
              </button>
              <button
                type="button"
                className={secondaryButton}
                disabled={action.isBusy}
                onClick={() => setIsDone(false)}
              >
                Go back
              </button>
            </div>
          </form>
        )}
        <Problem text={action.error} />
      </div>
    </details>
  )
}

export default Cancelling
