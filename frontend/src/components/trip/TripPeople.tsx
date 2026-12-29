import { Plus, UserPlus, X } from 'lucide-react'
import { useCallback, useState } from 'react'
import { Link } from 'react-router-dom'

import { useAuth } from '../../context/AuthContext'
import { useAction } from '../../hooks/useAction'
import { useLoad } from '../../hooks/useLoad'
import { people } from '../../lib/format'
import { genderOf, inYears, wishesOf } from '../../lib/travellers'
import {
  addToTrip,
  addTraveller,
  getTravellers,
  removeFromTrip,
} from '../../services/travellerService'
import type { TripTravellers } from '../../types/trip-details'
import type { TravellerDetails } from '../../types/travellers'
import TravellerForm from '../travellers/TravellerForm'
import { chipClass, Notice, Problem, textButton } from '../ui/basics'

interface TripPeopleProps {
  tripId: number
  /** Whether the user may take out people whom others added */
  canEdit: boolean
  onTrip: TripTravellers
  onChange: () => void
}

/** Who comes along, with the details that every ticket website asks for. */
function TripPeople({ tripId, canEdit, onTrip, onChange }: TripPeopleProps) {
  const token = useAuth().token ?? ''
  const load = useCallback(() => getTravellers(token), [token])
  const saved = useLoad(load)
  const action = useAction()
  const [isAdding, setIsAdding] = useState(false)

  const { places, travellers } = onTrip
  const missing = places - travellers.length
  const others = saved.data?.filter(({ id }) => !travellers.some((person) => person.id === id)) ?? []

  const add = (id: number) =>
    void action.run(async () => {
      await addToTrip(tripId, id, token)
      onChange()
    })

  const remove = (id: number) =>
    void action.run(async () => {
      await removeFromTrip(tripId, id, token)
      onChange()
    })

  async function saveNew(details: TravellerDetails) {
    const { id } = await addTraveller(details, token)
    setIsAdding(false)
    saved.reload()
    add(id)
  }

  return (
    <section className="rounded-2xl border border-slate-200 bg-white p-5 sm:p-6">
      <div className="flex flex-wrap items-baseline justify-between gap-x-4 gap-y-1">
        <h2 className="text-xl font-semibold text-slate-900">Who is travelling?</h2>
        <p className={`font-semibold ${missing > 0 ? 'text-slate-600' : 'text-emerald-800'}`}>
          {travellers.length} of {places} added
        </p>
      </div>
      {travellers.length === 0 && (
        <p className="mt-1 text-slate-600">
          Add everybody once. Then their names, ages and wishes are next to each ticket, ready to copy.
        </p>
      )}

      {travellers.length > 0 && (
        <ul className="mt-3 divide-y divide-slate-100">
          {travellers.map((person) => (
            <li key={person.id} className="flex items-center gap-3 py-3">
              <div className="min-w-0 flex-1">
                <p className="font-semibold break-words text-slate-900">{person.name}</p>
                <p className="text-slate-600">
                  {[
                    genderOf(person.gender),
                    `${inYears(person.age)} on this trip`,
                    wishesOf(person),
                    !person.mine && `added by ${person.savedBy}`,
                  ]
                    .filter(Boolean)
                    .join(', ')}
                </p>
              </div>
              {(person.mine || canEdit) && (
                <button
                  type="button"
                  aria-label={`Take ${person.name} out of this trip`}
                  title="Take out of this trip"
                  disabled={action.isBusy}
                  onClick={() => remove(person.id)}
                  className="flex size-11 shrink-0 items-center justify-center rounded-full text-slate-600 hover:bg-slate-100 hover:text-slate-900 disabled:opacity-50"
                >
                  <X aria-hidden className="size-5" />
                </button>
              )}
            </li>
          ))}
        </ul>
      )}

      {missing > 0 ? (
        <div className="mt-4">
          {others.length > 0 && (
            <p className="mb-2 font-medium text-slate-800">
              {people(missing)} still missing. Who comes along?
            </p>
          )}
          <div className="flex flex-wrap gap-2">
            {others.map((person) => (
              <button
                key={person.id}
                type="button"
                aria-label={`Add ${person.name} to this trip`}
                disabled={action.isBusy}
                onClick={() => add(person.id)}
                className={`${chipClass} flex min-h-11 max-w-full items-center gap-1.5 disabled:opacity-50`}
              >
                <Plus aria-hidden className="size-4 shrink-0" />
                <span className="truncate">{person.name}</span>
              </button>
            ))}
            <button
              type="button"
              disabled={action.isBusy}
              onClick={() => setIsAdding(true)}
              className={`${chipClass} flex min-h-11 items-center gap-1.5 border-dashed font-medium text-brand-700! disabled:opacity-50`}
            >
              <UserPlus aria-hidden className="size-4 shrink-0" />
              Somebody new
            </button>
          </div>
        </div>
      ) : missing < 0 ? (
        <div className="mt-4">
          <Notice tone="warning">
            The trip is now planned for {people(places)}. Take somebody out of this list, or change the number of
            travellers in the plan.
          </Notice>
        </div>
      ) : (
        <p className="mt-2 text-slate-600">
          Somebody else comes along? Change the number of travellers in the plan first, because prices and rooms
          depend on it.
        </p>
      )}
      {(action.error || saved.error) && (
        <div className="mt-4">
          <Problem text={action.error ?? saved.error} />
        </div>
      )}

      <p className="mt-4 text-sm text-slate-600">
        Everybody on this trip sees this list. Those who can change the trip also see dates of birth, to book for
        all. A name is wrong?{' '}
        <Link to="/travellers" className={textButton}>
          Change it in My travellers
        </Link>
      </p>

      <details className="mt-4 rounded-xl border border-slate-200 px-4 py-3">
        <summary className="cursor-pointer font-medium text-slate-800">Which ID do we need?</summary>
        <ul className="mt-3 list-disc space-y-1.5 pl-5 text-slate-700">
          <li>
            <strong>Every adult:</strong> an original photo ID with the same name as on the ticket. Aadhaar,
            passport, driving licence and voter ID work almost everywhere.
          </li>
          <li>
            <strong>Hotels</strong> ask every adult for it, not only the one who booked. Many do not take a PAN card.
          </li>
          <li>
            <strong>Children:</strong> a school ID or birth certificate. For a baby on a plane, take the birth
            certificate along.
          </li>
          <li>A paper copy is often not enough. Rules can change, so look at your ticket as well.</li>
        </ul>
        <div className="mt-3">
          <Notice tone="info">
            TripPilot does not ask for ID numbers, and does not store them. Type them only on the website where
            you book.
          </Notice>
        </div>
      </details>

      {isAdding && (
        <TravellerForm
          saveLabel="Save and add to this trip"
          onSave={saveNew}
          onClose={() => setIsAdding(false)}
        />
      )}
    </section>
  )
}

export default TripPeople
