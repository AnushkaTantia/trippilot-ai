import { useCallback, useState, type FormEvent } from 'react'

import { useAuth } from '../../context/AuthContext'
import { useAction } from '../../hooks/useAction'
import { useLoad } from '../../hooks/useLoad'
import { money, shortDate, time } from '../../lib/format'
import {
  getOwnBookings,
  removeOwnBooking,
  saveOwnBooking,
} from '../../services/tripDetailsService'
import type { BookingSite, OwnBooking, ToBook } from '../../types/trip-details'
import {
  Card,
  Hint,
  inputClass,
  primaryButton,
  Problem,
  secondaryButton,
} from '../ui/basics'
import { iconFor } from './icons'

/** What to type on the website, in the order most sites ask for it. */
function facts({ type, details }: ToBook): [string, string][] {
  const people = `${details.travelers} ${details.travelers === 1 ? 'person' : 'people'}`
  const rows: [string, string | null][] =
    type === 'HOTEL'
      ? [
          ['Check in', details.checkIn && shortDate(details.checkIn)],
          ['Check out', details.checkOut && shortDate(details.checkOut)],
          ['Guests', people],
          ['Rooms', String(details.rooms ?? 1)],
        ]
      : [
          ['From', details.from],
          ['To', details.to],
          ['Date', shortDate(details.departure)],
          ['Leave around', time(details.departure)],
          [
            'Arrive around',
            details.arrival &&
              (details.arrival.slice(0, 10) === details.departure.slice(0, 10)
                ? time(details.arrival)
                : `${time(details.arrival)}, ${shortDate(details.arrival)}`),
          ],
          ['Class', details.travelClass],
          ['Travellers', people],
        ]
  return rows.filter((row): row is [string, string] => Boolean(row[1]))
}

const TIPS: Record<string, string> = {
  TRAIN: 'Pick any train that leaves near this time. If your timing changes a lot, plan the trip again.',
  FLIGHT: 'Pick any flight that leaves near this time.',
  HOTEL: 'If this hotel is full or not listed, any hotel in the same area fits your plan.',
  CAB: 'Book an outstation cab for this ride.',
}

interface SiteLinkProps {
  site: BookingSite
  className: string
  /** Goes before the name, as in "Book on IRCTC". */
  action?: string
}

function SiteLink({ site, className, action }: SiteLinkProps) {
  return (
    <a href={site.url} target="_blank" rel="noopener noreferrer" className={className}>
      {action} {site.name}
      <span aria-hidden> ↗</span>
      <span className="sr-only"> (opens in a new tab)</span>
    </a>
  )
}

interface ItemProps {
  item: ToBook
  tripId: number
  canEdit: boolean
  onChange: () => void
}

function BookAhead({ item, tripId, canEdit, onChange }: ItemProps) {
  const token = useAuth().token ?? ''
  const action = useAction()
  const [isEditing, setIsEditing] = useState(false)
  const [copied, setCopied] = useState(false)
  const { booking } = item
  const rows = facts(item)
  const [first, ...others] = item.sites

  function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const amount = String(form.get('amount'))
    void action.run(async () => {
      await saveOwnBooking(
        tripId,
        item.offerId,
        {
          reference: String(form.get('reference')).trim() || null,
          amount: amount ? Number(amount) : null,
        },
        token,
      )
      setIsEditing(false)
      onChange()
    })
  }

  function undo() {
    void action.run(async () => {
      if (!booking) return
      await removeOwnBooking(tripId, booking.id, token)
      setIsEditing(false)
      onChange()
    })
  }

  async function copy() {
    const text = [item.title, ...rows.map(([label, value]) => `${label}: ${value}`)]
    try {
      await navigator.clipboard.writeText(text.join('\n'))
      setCopied(true)
      setTimeout(() => setCopied(false), 2000)
    } catch {
      // The browser does not allow it. The details are on screen anyway.
    }
  }

  return (
    <li
      className={`rounded-2xl border bg-white p-5 shadow-sm sm:p-6 ${
        booking ? 'border-emerald-300' : 'border-slate-200'
      }`}
    >
      <div className="flex items-start gap-4">
        <span
          aria-hidden
          className={`flex h-11 w-11 shrink-0 items-center justify-center rounded-xl text-xl ${
            booking ? 'bg-emerald-50' : 'bg-sky-50'
          }`}
        >
          {iconFor(item.type)}
        </span>
        <div className="min-w-0 flex-1">
          <h3 className="font-semibold text-slate-900">{item.title}</h3>
          <p className="mt-0.5 text-sm text-slate-500">
            {booking?.amount != null
              ? `You paid ${money(booking.amount)}`
              : `About ${money(item.estimate)} in total`}
          </p>
        </div>
        {booking && (
          <span className="shrink-0 rounded-full bg-emerald-50 px-3 py-1 text-sm font-semibold text-emerald-800">
            <span aria-hidden>✓ </span>Booked
          </span>
        )}
      </div>

      {booking?.reference && (
        <p className="mt-4 rounded-xl bg-emerald-50 px-4 py-3 text-sm text-emerald-900">
          Booking number{' '}
          <span className="select-all break-all font-bold">{booking.reference}</span>
        </p>
      )}

      <dl className="mt-4 flex flex-wrap gap-x-8 gap-y-3 rounded-xl bg-slate-50 p-4 text-sm">
        {rows.map(([label, value]) => (
          <div key={label}>
            <dt className="text-slate-500">{label}</dt>
            <dd className="font-semibold text-slate-900">{value}</dd>
          </div>
        ))}
      </dl>

      {!booking && (
        <>
          {item.opensOn && (
            <p className="mt-4 rounded-xl bg-amber-50 px-4 py-3 text-sm text-amber-900">
              Too early to book: tickets go on sale 60 days before the journey, on{' '}
              <strong>{shortDate(item.opensOn)}</strong>.
            </p>
          )}
          <p className="mt-4 text-sm text-slate-600">{TIPS[item.type]}</p>
          <div className="mt-4 flex flex-wrap gap-3">
            <SiteLink
              site={first}
              action="Book on"
              className={`${primaryButton} inline-block`}
            />
            {others.map((site) => (
              <SiteLink
                key={site.name}
                site={site}
                action="See on"
                className={`${secondaryButton} inline-block`}
              />
            ))}
            <button type="button" className={secondaryButton} onClick={() => void copy()}>
              <span aria-live="polite">{copied ? 'Copied' : 'Copy details'}</span>
            </button>
          </div>
        </>
      )}

      {canEdit && !isEditing && (
        <div className="mt-4 border-t border-slate-100 pt-4">
          <button
            type="button"
            className="text-sm font-semibold text-sky-700 hover:text-sky-900"
            onClick={() => setIsEditing(true)}
          >
            {booking ? 'Change details' : 'I have booked this'}
          </button>
        </div>
      )}

      {isEditing && (
        <form onSubmit={save} className="mt-4 border-t border-slate-100 pt-4">
          <div className="grid gap-4 sm:grid-cols-2">
            <label className="text-sm font-medium text-slate-700">
              {item.type === 'TRAIN' ? 'PNR number' : 'Booking number'} (optional)
              <input
                name="reference"
                maxLength={50}
                autoComplete="off"
                defaultValue={booking?.reference ?? ''}
                className={`${inputClass} mt-1.5`}
              />
            </label>
            <label className="text-sm font-medium text-slate-700">
              What you paid, in ₹ (optional)
              <input
                name="amount"
                type="number"
                inputMode="decimal"
                min="0.01"
                max="10000000"
                step="0.01"
                defaultValue={booking?.amount ?? ''}
                className={`${inputClass} mt-1.5`}
              />
            </label>
          </div>
          <p className="mt-2 text-xs text-slate-500">
            What you paid is added to the trip&apos;s costs and shared by the group.
          </p>
          <div className="mt-4 flex flex-wrap gap-3">
            <button type="submit" className={primaryButton} disabled={action.isBusy}>
              {action.isBusy ? 'Saving...' : 'Save'}
            </button>
            <button
              type="button"
              className={secondaryButton}
              disabled={action.isBusy}
              onClick={() => setIsEditing(false)}
            >
              Close
            </button>
            {booking && (
              <button
                type="button"
                className="px-2 text-sm font-semibold text-red-600 hover:text-red-800"
                disabled={action.isBusy}
                onClick={undo}
              >
                Mark as not booked
              </button>
            )}
          </div>
        </form>
      )}
      {action.error && (
        <div className="mt-3">
          <Problem text={action.error} />
        </div>
      )}
    </li>
  )
}

function EarlierBookings({
  bookings,
  tripId,
  canEdit,
  onChange,
}: Omit<ItemProps, 'item'> & { bookings: OwnBooking[] }) {
  const token = useAuth().token ?? ''
  const action = useAction()

  return (
    <section className="rounded-2xl border border-amber-200 bg-amber-50 p-5 text-sm text-amber-900 sm:p-6">
      <h3 className="font-semibold">Your plan changed after you booked these</h3>
      <p className="mt-1">
        Check whether you still need them. If not, cancel them on the website where you
        booked.
      </p>
      <ul className="mt-3 divide-y divide-amber-200">
        {bookings.map((booking) => (
          <li key={booking.id} className="flex flex-wrap items-center gap-x-4 gap-y-1 py-3">
            <span className="min-w-0 flex-1">
              <strong>{booking.title}</strong>, {shortDate(booking.startsAt)}
              {booking.reference && ` · ${booking.reference}`}
            </span>
            {canEdit && (
              <button
                type="button"
                className="font-semibold underline"
                disabled={action.isBusy}
                onClick={() =>
                  void action.run(async () => {
                    await removeOwnBooking(tripId, booking.id, token)
                    onChange()
                  })
                }
              >
                Remove from this list
              </button>
            )}
          </li>
        ))}
      </ul>
      <Problem text={action.error} />
    </section>
  )
}

/** What to book on which website, and what is booked already. */
function OwnBookings({ tripId, canEdit }: { tripId: number; canEdit: boolean }) {
  const token = useAuth().token ?? ''
  const load = useCallback(() => getOwnBookings(tripId, token), [tripId, token])
  const { data, error, reload } = useLoad(load)

  if (!data) return error ? <Problem text={error} /> : <Hint>Loading bookings...</Hint>

  const ahead = data.toBook.filter((item) => item.ahead)
  const onTheDay = data.toBook.filter((item) => !item.ahead)
  const booked = ahead.filter((item) => item.booking).length
  const isDone = ahead.length > 0 && booked === ahead.length

  if (data.toBook.length === 0 && data.notInPlan.length === 0) {
    return (
      <Card>
        <Hint>There is nothing to book for this trip yet.</Hint>
      </Card>
    )
  }

  return (
    <div className="space-y-6">
      <section
        className={`rounded-2xl p-5 sm:p-6 ${
          isDone ? 'bg-emerald-700 text-white' : 'bg-slate-900 text-white'
        }`}
      >
        <div className="flex flex-wrap items-baseline justify-between gap-2">
          <h2 className="text-xl font-bold">
            {isDone ? 'Everything is booked. Have a lovely trip!' : 'Book your trip'}
          </h2>
          <p className="text-sm font-semibold">
            {booked} of {ahead.length} booked
          </p>
        </div>
        <div className="mt-4 h-2 overflow-hidden rounded-full bg-white/20">
          <div
            className="h-full rounded-full bg-white transition-all"
            style={{ width: `${ahead.length ? (booked / ahead.length) * 100 : 0}%` }}
          />
        </div>
        <p className="mt-4 text-sm text-white/85">
          You book and pay on each company&apos;s own website, so your ticket comes straight
          from them. Times and prices here are estimates: the website shows the real ones.
          TripPilot is not connected to these companies.
        </p>
      </section>

      {data.notInPlan.length > 0 && (
        <EarlierBookings
          bookings={data.notInPlan}
          tripId={tripId}
          canEdit={canEdit}
          onChange={reload}
        />
      )}
      <Problem text={error} />

      {ahead.length > 0 && (
        <section>
          <h2 className="mb-3 text-lg font-semibold text-slate-900">Book before you go</h2>
          <ul className="space-y-4">
            {ahead.map((item) => (
              <BookAhead
                key={item.offerId}
                item={item}
                tripId={tripId}
                canEdit={canEdit}
                onChange={reload}
              />
            ))}
          </ul>
        </section>
      )}

      {onTheDay.length > 0 && (
        <Card title="On the day">
          <p className="-mt-2 text-sm text-slate-500">
            Nothing to do now. Call a cab when you need it, and phone the restaurant if you
            want to be sure of a table.
          </p>
          <ul className="mt-3 divide-y divide-slate-100">
            {onTheDay.map((item) => (
              <li
                key={item.offerId}
                className="flex flex-wrap items-center gap-x-4 gap-y-2 py-3 text-sm"
              >
                <span aria-hidden>{iconFor(item.type)}</span>
                <div className="min-w-40 flex-1">
                  <p className="font-medium text-slate-900">{item.title}</p>
                  <p className="text-slate-500">
                    {shortDate(item.startsAt)}, {time(item.startsAt)}
                    {item.estimate > 0 && ` · about ${money(item.estimate)}`}
                  </p>
                </div>
                <div className="flex gap-4">
                  {item.sites.map((site) => (
                    <SiteLink
                      key={site.name}
                      site={site}
                      className="py-1 font-semibold text-sky-700 hover:text-sky-900"
                    />
                  ))}
                </div>
              </li>
            ))}
          </ul>
        </Card>
      )}
    </div>
  )
}

export default OwnBookings
