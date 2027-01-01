import { Check, ExternalLink, Paperclip } from 'lucide-react'
import { useCallback, useState, type FormEvent, type ReactNode } from 'react'
import { Link } from 'react-router-dom'

import { useAuth } from '../../context/AuthContext'
import { useAction } from '../../hooks/useAction'
import { useLoad } from '../../hooks/useLoad'
import { usually } from '../../lib/estimates'
import { money, shortDate, time } from '../../lib/format'
import { party } from '../../lib/needs'
import {
  getOwnBookings,
  removeOwnBooking,
  saveOwnBooking,
} from '../../services/tripDetailsService'
import { genderOf, longDate, wishesFor } from '../../lib/travellers'
import type { BookingSite, OwnBooking, TicketStatus, ToBook, TripTraveller } from '../../types/trip-details'
import HotelFacts from '../hotels/HotelFacts'
import HotelQuestions from '../hotels/HotelQuestions'
import {
  Card,
  Hint,
  inputClass,
  labelClass,
  Loading,
  primaryButton,
  Problem,
  secondaryButton,
  textButton,
} from '../ui/basics'
import Cancelling from './Cancelling'
import { TypeIcon } from './icons'
import Passengers from './Passengers'
import { TicketNote, TicketStatusField } from './TicketStatus'
import { TrainChecks, TrainNames } from './Trains'

/** What to type on the website, in the order most sites ask for it. */
function facts({ type, details }: ToBook): [string, string][] {
  const people = party(details.travelers, details.childAges)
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
  TRAIN: 'Our train times are from an older timetable, and some trains do not run every day. Check it first. If it does not run, pick another one that leaves near this time.',
  BUS: 'Choose your date on the website, and any bus that leaves near this time. If you find none, ask at the bus stand: many government buses sell tickets only there.',
  FLIGHT: 'Pick any flight that leaves near this time. Before you pay, look at how many kilos of baggage are included: more costs extra, and most at the airport.',
  HOTEL: 'If this hotel is full or not listed, any hotel in the same area fits your plan.',
  CAB: 'Book an outstation cab for this ride.',
}

/** The official one. It cannot be opened with a train filled in. */
const ENQUIRY: BookingSite = {
  name: 'Indian Railways train enquiry',
  url: 'https://enquiry.indianrail.gov.in/mntes/',
}

const PNR_STATUS: BookingSite = {
  name: 'Check the PNR at Indian Railways',
  url: 'https://www.indianrail.gov.in/enquiry/PNR/PnrEnquiry.html?locale=en',
}

/** "Meera Rao, Female, 62 years, Lower berth". Airlines also ask for the date of birth. */
function passengerText(type: ToBook['type'], person: TripTraveller): string {
  const { name, gender, age, birthDate } = person
  return [
    name,
    genderOf(gender),
    `age ${age}`,
    type === 'FLIGHT' && birthDate && `born on ${longDate(birthDate)}`,
    wishesFor(type, person),
  ]
    .filter(Boolean)
    .join(', ')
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
      <ExternalLink aria-hidden className="size-4 shrink-0" />
      <span className="sr-only"> (opens in a new tab)</span>
    </a>
  )
}

interface ItemProps {
  item: ToBook
  people: TripTraveller[]
  tripId: number
  canEdit: boolean
  onChange: () => void
}

function BookAhead({ item, people, tripId, canEdit, onChange }: ItemProps) {
  const token = useAuth().token ?? ''
  const action = useAction()
  const [isEditing, setIsEditing] = useState(false)
  const [copied, setCopied] = useState(false)
  const { booking } = item
  const { trains } = item.details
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
          ticketStatus: (form.get('ticketStatus') || null) as TicketStatus | null,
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
    const text = [
      item.title,
      ...trains.map(({ number, name }) => `Train: ${number} ${name}`),
      ...rows.map(([label, value]) => `${label}: ${value}`),
      ...people.map((person, index) => `${index + 1}. ${passengerText(item.type, person)}`),
    ]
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
      className={`rounded-2xl border bg-white p-5 sm:p-6 ${
        !booking
          ? 'border-slate-200'
          : booking.ticketStatus === 'WAITING'
            ? 'border-red-300'
            : 'border-emerald-300'
      }`}
    >
      <div className="flex items-start gap-4 max-sm:flex-wrap">
        <TypeIcon type={item.type} isLarge />
        <div className="min-w-0 flex-1">
          <h3 className="text-lg font-semibold text-slate-900">{item.title}</h3>
          <p className="mt-0.5 text-slate-600">
            {booking?.amount != null
              ? `You paid ${money(booking.amount)}`
              : `About ${money(item.estimate)} in total${item.range ? `, ${usually(item.range)}` : ''}`}
          </p>
          {trains.length > 0 && (
            <div className="mt-2">
              <TrainNames trains={trains} />
            </div>
          )}
        </div>
        {booking && (
          <div className="shrink-0 text-sm font-semibold max-sm:order-first max-sm:w-full">
            {booking.ticketStatus === 'WAITING' ? (
              <span className="inline-block rounded-full bg-red-50 px-3 py-1 text-red-800">Waiting list</span>
            ) : (
              <span className="inline-flex items-center gap-1 rounded-full bg-emerald-50 px-3 py-1 text-emerald-800">
                <Check aria-hidden className="size-4" />
                Booked
              </span>
            )}
          </div>
        )}
      </div>

      {booking?.reference && (
        <p className="mt-4 rounded-xl bg-emerald-50 px-4 py-3 text-sm text-emerald-900">
          Booking number{' '}
          <span className="select-all break-all font-bold">{booking.reference}</span>
        </p>
      )}

      {booking?.ticketStatus && <TicketNote status={booking.ticketStatus} />}
      {booking && item.type === 'TRAIN' && booking.ticketStatus !== 'CONFIRMED' && (
        <SiteLink site={PNR_STATUS} className={`${textButton} mt-2 min-h-11`} />
      )}

      {item.details.hotel && (
        <div className="mt-3">
          <HotelFacts about={item.details.hotel} name={item.title} />
        </div>
      )}

      <dl className="mt-4 flex flex-wrap gap-x-8 gap-y-3 rounded-xl bg-slate-50 p-4">
        {rows.map(([label, value]) => (
          <div key={label}>
            <dt className="text-slate-600">{label}</dt>
            <dd className="font-semibold text-slate-900">{value}</dd>
          </div>
        ))}
      </dl>
      <Passengers type={item.type} people={people} isBooked={booking !== null} />

      {!booking && (
        <>
          {item.opensOn && (
            <p className="mt-4 rounded-xl bg-accent-50 px-4 py-3 text-amber-950">
              Too early to book: tickets go on sale 60 days before the journey, on{' '}
              <strong>{shortDate(item.opensOn)}</strong>.
            </p>
          )}
          {trains.length > 1 && (
            <p className="mt-4 font-medium text-slate-900">
              You need a separate ticket for each of the {trains.length} trains.
            </p>
          )}
          <p className="mt-4 text-slate-600">{TIPS[item.type]}</p>
          {item.type === 'HOTEL' && (
            <div className="mt-4">
              <HotelQuestions hasChildren={item.details.childAges.length > 0} />
            </div>
          )}
          {trains.length > 0 && (
            <div className="flex flex-wrap gap-x-6">
              <TrainChecks trains={trains} />
              <SiteLink site={ENQUIRY} className={`${textButton} min-h-11`} />
            </div>
          )}
          <div className="mt-4 flex flex-wrap gap-3">
            <SiteLink
              site={first}
              action="Book on"
              className={primaryButton}
            />
            {others.map((site) => (
              <SiteLink
                key={site.name}
                site={site}
                action="See on"
                className={secondaryButton}
              />
            ))}
            <button type="button" className={secondaryButton} onClick={() => void copy()}>
              <span aria-live="polite">{copied ? 'Copied' : 'Copy details'}</span>
            </button>
          </div>
        </>
      )}

      {booking && canEdit && !isEditing && (
        <Cancelling
          tripId={tripId}
          type={item.type}
          booking={booking}
          cancellation={item.cancellation}
          onChange={onChange}
        />
      )}

      {canEdit && !isEditing && (
        <div className="mt-4 flex flex-wrap gap-x-6 gap-y-2 border-t border-slate-100 pt-4">
          <button
            type="button"
            className={textButton}
            onClick={() => setIsEditing(true)}
          >
            {booking ? 'Change details' : 'I have booked this'}
          </button>
          {booking && (
            <Link to="?tab=tickets" className={textButton}>
              <Paperclip aria-hidden className="size-4" />
              Keep the ticket here
            </Link>
          )}
        </div>
      )}

      {isEditing && (
        <form onSubmit={save} className="mt-4 border-t border-slate-100 pt-4">
          <div className="grid gap-4 sm:grid-cols-2">
            <label className={labelClass}>
              {item.type === 'TRAIN' ? 'PNR number' : 'Booking number'} (optional)
              <input
                name="reference"
                maxLength={50}
                autoComplete="off"
                defaultValue={booking?.reference ?? ''}
                className={`${inputClass} mt-1.5`}
              />
            </label>
            <label className={labelClass}>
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
            {item.type === 'TRAIN' && (
              <TicketStatusField value={booking?.ticketStatus ?? null} tickets={trains.length} />
            )}
          </div>
          <p className="mt-2 text-sm text-slate-600">
            Type the whole sum, with taxes and fees. It is added to the trip&apos;s costs and shared by the group.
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
                className="px-2 font-semibold text-red-700 hover:underline"
                disabled={action.isBusy}
                onClick={undo}
              >
                Not booked after all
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
}: Omit<ItemProps, 'item' | 'people'> & { bookings: OwnBooking[] }) {
  const token = useAuth().token ?? ''
  const action = useAction()

  return (
    <section className="rounded-2xl border border-accent-300 bg-accent-50 p-5 text-amber-950 sm:p-6">
      <h3 className="font-semibold">Your plan changed after you booked these</h3>
      <p className="mt-1">
        Check whether you still need them. If not, cancel them on the website where you
        booked.
      </p>
      <ul className="mt-3 divide-y divide-accent-200">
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
            {canEdit && (
              <div className="w-full">
                <Cancelling
                  tripId={tripId}
                  type={booking.type}
                  booking={booking}
                  cancellation={null}
                  onChange={onChange}
                />
              </div>
            )}
          </li>
        ))}
      </ul>
      <Problem text={action.error} />
    </section>
  )
}

interface OwnBookingsProps {
  tripId: number
  canEdit: boolean
  people: TripTraveller[]
  /** Comes before the list of what to book */
  children: ReactNode
}

/** What to book on which website, and what is booked already. */
function OwnBookings({ tripId, canEdit, people, children }: OwnBookingsProps) {
  const token = useAuth().token ?? ''
  const load = useCallback(() => getOwnBookings(tripId, token), [tripId, token])
  const { data, error, reload } = useLoad(load)

  if (!data) return error ? <Problem text={error} onRetry={reload} /> : <Loading cards={3} />

  const ahead = data.toBook.filter((item) => item.ahead)
  const onTheDay = data.toBook.filter((item) => !item.ahead)
  // A ticket on the waiting list is paid, but nobody can travel with it.
  const waiting = ahead.filter((item) => item.booking?.ticketStatus === 'WAITING').length
  const booked = ahead.filter((item) => item.booking).length - waiting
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
          isDone ? 'bg-emerald-800 text-white' : 'bg-brand-900 text-white'
        }`}
      >
        <div className="flex flex-wrap items-baseline justify-between gap-2">
          <h2 className="text-2xl font-bold">
            {isDone
              ? 'Everything is booked. Have a lovely trip!'
              : waiting > 0 && booked + waiting === ahead.length
                ? 'You are still on a waiting list'
                : 'Book your trip'}
          </h2>
          <p className="font-semibold">
            {booked} of {ahead.length} booked{waiting > 0 && `, ${waiting} on a waiting list`}
          </p>
        </div>
        <div className="mt-4 h-2 overflow-hidden rounded-full bg-white/20">
          <div
            className="h-full rounded-full bg-accent-400 transition-all"
            style={{ width: `${ahead.length ? (booked / ahead.length) * 100 : 0}%` }}
          />
        </div>
        <p className="mt-4 text-white/90">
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

      {children}

      {ahead.length > 0 && (
        <section>
          <h2 className="mb-3 text-xl font-semibold text-slate-900">Book before you go</h2>
          <ul className="space-y-4">
            {ahead.map((item) => (
              <BookAhead
                key={item.offerId}
                item={item}
                people={people}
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
          <p className="-mt-2 text-slate-600">
            Nothing to do now. Call a cab when you need it, and phone the restaurant if you
            want to be sure of a table.
          </p>
          <ul className="mt-3 divide-y divide-slate-100">
            {onTheDay.map((item) => (
              <li
                key={item.offerId}
                className="flex flex-wrap items-center gap-x-4 gap-y-2 py-3"
              >
                <TypeIcon type={item.type} />
                <div className="min-w-40 flex-1">
                  <p className="font-medium text-slate-900">{item.title}</p>
                  <p className="text-slate-600">
                    {shortDate(item.startsAt)}, {time(item.startsAt)}
                    {item.estimate > 0 && ` · about ${money(item.estimate)}`}
                  </p>
                </div>
                <div className="flex gap-4">
                  {item.sites.map((site) => (
                    <SiteLink
                      key={site.name}
                      site={site}
                      className={`${textButton} py-1`}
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
