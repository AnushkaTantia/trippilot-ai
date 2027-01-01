import { useCallback } from 'react'
import { useParams } from 'react-router-dom'

import PrintPage from '../components/trip/PrintPage'
import TripProblem from '../components/trips/TripProblem'
import { Loading } from '../components/ui/basics'
import { useAuth } from '../context/AuthContext'
import { useLoad } from '../hooks/useLoad'
import { dateRange, money, people, shortDate, time } from '../lib/format'
import { genderOf, inYears } from '../lib/travellers'
import { getOwnBookings } from '../services/tripDetailsService'
import { getTripById } from '../services/tripService'
import { getTripTravellers } from '../services/travellerService'
import type { OwnBooking, ToBook } from '../types/trip-details'

const NUMBERS = [
  ['Police, fire, ambulance', '112'],
  ['Railways', '139'],
  ['Help for tourists', '1363'],
  ['Consumer helpline', '1915'],
]

const STATUS = { CONFIRMED: 'Confirmed (CNF)', RAC: 'RAC', WAITING: 'Waiting list, not valid yet' }

/** "Tue, 9 Feb, 18:05", or the days of a stay */
function when({ type, startsAt, details }: ToBook): string {
  return type === 'HOTEL' && details.checkIn && details.checkOut
    ? `${shortDate(details.checkIn)} to ${shortDate(details.checkOut)}`
    : `${shortDate(startsAt)}, around ${time(startsAt)}`
}

function facts({ type, details }: ToBook): (string | null | false)[] {
  const { hotel, trains, travelClass, rooms, from, to } = details
  return type === 'HOTEL'
    ? [
        rooms !== null && (rooms === 1 ? '1 room' : `${rooms} rooms`),
        hotel?.address ?? null,
        hotel?.phone ? `Phone ${hotel.phone}` : null,
      ]
    : [
        from && to && `${from} to ${to}`,
        trains.length > 0 && `Train ${trains.map(({ number, name }) => `${number} ${name}`).join(', then ')}`,
        travelClass,
      ]
}

function Reference({ booking }: { booking: OwnBooking }) {
  return (
    <>
      <span className="font-bold break-all">{booking.reference ?? 'See your ticket'}</span>
      {booking.ticketStatus && <span className="block text-sm">{STATUS[booking.ticketStatus]}</span>}
      {booking.amount !== null && <span className="block text-sm">{money(booking.amount)} paid</span>}
    </>
  )
}

/** One page for the bag: who travels, what is booked, and whom to call. */
function TripSheet({ tripId }: { tripId: number }) {
  const token = useAuth().token ?? ''
  const load = useCallback(async () => {
    const [trip, bookings, onTrip] = await Promise.all([
      getTripById(tripId, token),
      getOwnBookings(tripId, token),
      getTripTravellers(tripId, token),
    ])
    return { trip, bookings, travellers: onTrip.travellers }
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

  const { trip, bookings, travellers } = data
  const booked = bookings.toBook.flatMap((item) => (item.booking ? [{ item, booking: item.booking }] : []))
  const open = bookings.toBook.filter((item) => item.ahead && !item.booking)
  const heading = 'mb-2 border-b border-slate-300 pb-1 text-lg font-bold text-brand-900'

  return (
    <PrintPage
      title={`Trip sheet: ${trip.title}`}
      back={{ to: `/trips/${tripId}?tab=tickets`, label: 'Back to the tickets' }}
    >
      <div>
        <p className="font-semibold text-brand-700">TripPilot trip sheet</p>
        <h1 className="text-2xl font-bold text-slate-900 sm:text-3xl">{trip.title}</h1>
        <p className="mt-1 text-slate-700">
          {dateRange(trip.startDate, trip.endDate)}, {people(trip.travelerCount)}
        </p>
      </div>

      {travellers.length > 0 && (
        <section>
          <h2 className={heading}>Who is travelling</h2>
          <ol className="list-decimal pl-5 sm:columns-2">
            {travellers.map((person) => (
              <li key={person.id}>
                {person.name}, {genderOf(person.gender)}, {inYears(person.age)}
              </li>
            ))}
          </ol>
        </section>
      )}

      <section>
        <h2 className={heading}>Booked</h2>
        {booked.length === 0 && bookings.notInPlan.length === 0 && <p>Nothing yet.</p>}
        <ul className="divide-y divide-slate-200">
          {booked.map(({ item, booking }) => (
            <li key={booking.id} className="grid break-inside-avoid gap-x-6 gap-y-1 py-3 sm:grid-cols-[1fr_14rem] print:grid-cols-[1fr_14rem]">
              <div>
                <p className="font-semibold text-slate-900">{item.title}</p>
                <p>{when(item)}</p>
                {facts(item)
                  .filter(Boolean)
                  .map((fact) => (
                    <p key={String(fact)} className="text-sm text-slate-700">
                      {fact}
                    </p>
                  ))}
              </div>
              <p>
                <span className="block text-sm text-slate-600">
                  {item.type === 'TRAIN' ? 'PNR number' : 'Booking number'}
                </span>
                <Reference booking={booking} />
              </p>
            </li>
          ))}
          {bookings.notInPlan.map((booking) => (
            <li key={booking.id} className="grid break-inside-avoid gap-x-6 gap-y-1 py-3 sm:grid-cols-[1fr_14rem] print:grid-cols-[1fr_14rem]">
              <div>
                <p className="font-semibold text-slate-900">{booking.title}</p>
                <p>{shortDate(booking.startsAt)}</p>
                <p className="text-sm text-slate-700">No longer part of the plan</p>
              </div>
              <p>
                <span className="block text-sm text-slate-600">Booking number</span>
                <Reference booking={booking} />
              </p>
            </li>
          ))}
        </ul>
      </section>

      {open.length > 0 && (
        <section>
          <h2 className={heading}>Still to book</h2>
          <ul className="space-y-1">
            {open.map((item) => (
              <li key={item.offerId}>
                <span aria-hidden>☐ </span>
                {item.title}, {when(item)}
              </li>
            ))}
          </ul>
        </section>
      )}

      <section className="break-inside-avoid">
        <h2 className={heading}>Numbers to call</h2>
        <ul className="grid gap-x-8 gap-y-1 sm:grid-cols-2 print:grid-cols-2">
          {NUMBERS.map(([name, number]) => (
            <li key={number} className="flex justify-between gap-4">
              {name} <strong>{number}</strong>
            </li>
          ))}
        </ul>
      </section>

      <p className="border-t border-slate-300 pt-3 text-sm text-slate-600">
        This sheet is not a ticket. Take your real tickets and an original photo ID for every adult. The exact times
        are on your tickets.
      </p>
    </PrintPage>
  )
}

function TripSheetPage() {
  const { tripId = '' } = useParams()
  return /^\d+$/.test(tripId) ? (
    <TripSheet tripId={Number(tripId)} />
  ) : (
    <TripProblem text="The address is not complete. Open the trip from your list." />
  )
}

export default TripSheetPage
