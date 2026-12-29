import { Pencil, Trash2, UserPlus, UserRound, UsersRound } from 'lucide-react'
import { useCallback, useState } from 'react'

import TravellerForm from '../components/travellers/TravellerForm'
import {
  EmptyState,
  Loading,
  Page,
  primaryButton,
  Problem,
  textButton,
} from '../components/ui/basics'
import ConfirmDialog from '../components/ui/ConfirmDialog'
import { useAuth } from '../context/AuthContext'
import { useAction } from '../hooks/useAction'
import { useLoad } from '../hooks/useLoad'
import { ageOn, genderOf, inYears, longDate, wishesOf } from '../lib/travellers'
import { today } from '../lib/trips'
import {
  addTraveller,
  changeTraveller,
  deleteTraveller,
  getTravellers,
} from '../services/travellerService'
import type { Traveller, TravellerDetails } from '../types/travellers'

/** Family and friends, saved once so that nobody has to look for their details again. */
function TravellersPage() {
  const token = useAuth().token ?? ''
  const load = useCallback(() => getTravellers(token), [token])
  const { data, error, reload } = useLoad(load)
  const deleting = useAction()
  const [edited, setEdited] = useState<Traveller | 'NEW' | null>(null)
  const [toDelete, setToDelete] = useState<Traveller | null>(null)

  async function save(details: TravellerDetails) {
    if (edited === 'NEW') await addTraveller(details, token)
    else if (edited) await changeTraveller(edited.id, details, token)
    setEdited(null)
    reload()
  }

  function remove() {
    void deleting.run(async () => {
      if (!toDelete) return
      await deleteTraveller(toDelete.id, token)
      setToDelete(null)
      reload()
    })
  }

  const addButton = (
    <button type="button" className={primaryButton} onClick={() => setEdited('NEW')}>
      <UserPlus aria-hidden className="size-5" />
      Add a person
    </button>
  )

  return (
    <Page
      title="My travellers"
      text="Save yourself, your family and friends once. Then you have names and ages at hand when you book."
      actions={data && data.length > 0 && addButton}
      isNarrow
    >
      <Problem text={error} onRetry={reload} />
      {!data && !error && <Loading cards={2} />}
      {data?.length === 0 && (
        <EmptyState
          icon={UsersRound}
          title="Nobody saved yet"
          text="Begin with yourself. It takes a minute, and you need it only once."
        >
          {addButton}
        </EmptyState>
      )}
      {data && data.length > 0 && (
        <ul className="space-y-4">
          {data.map((person) => (
            <li
              key={person.id}
              className="flex flex-wrap items-center gap-x-4 gap-y-3 rounded-2xl border border-slate-200 bg-white p-5"
            >
              <span className="flex size-12 shrink-0 items-center justify-center rounded-full bg-brand-50 text-brand-700">
                <UserRound aria-hidden className="size-6" />
              </span>
              <div className="min-w-48 flex-1">
                <h2 className="text-lg font-semibold break-words text-slate-900">{person.name}</h2>
                <p className="text-slate-600">
                  {genderOf(person.gender)}, {inYears(ageOn(person.birthDate, today()))}, born on{' '}
                  {longDate(person.birthDate)}
                </p>
                {wishesOf(person) && <p className="text-slate-600">Likes: {wishesOf(person)}</p>}
              </div>
              <div className="flex gap-5">
                <button
                  type="button"
                  aria-label={`Change ${person.name}`}
                  className={`${textButton} min-h-11`}
                  onClick={() => setEdited(person)}
                >
                  <Pencil aria-hidden className="size-4" />
                  Change
                </button>
                <button
                  type="button"
                  aria-label={`Delete ${person.name}`}
                  className={`${textButton} min-h-11 text-red-700! hover:text-red-900!`}
                  onClick={() => {
                    deleting.clearError()
                    setToDelete(person)
                  }}
                >
                  <Trash2 aria-hidden className="size-4" />
                  Delete
                </button>
              </div>
            </li>
          ))}
        </ul>
      )}
      <p className="mt-6 text-slate-600">
        Only you see this list. When you add somebody to a trip, the others on that trip see their name, age and
        wishes. We never ask for the number of an ID card: you type it only on the website where you book.
      </p>

      {edited && (
        <TravellerForm
          traveller={edited === 'NEW' ? undefined : edited}
          onSave={save}
          onClose={() => setEdited(null)}
        />
      )}
      <ConfirmDialog
        isOpen={toDelete !== null}
        title={`Delete ${toDelete?.name ?? ''}?`}
        description="They also disappear from the trips to which you added them. Tickets that you booked stay booked."
        confirmLabel="Delete"
        busyLabel="Deleting..."
        isLoading={deleting.isBusy}
        error={deleting.error}
        onConfirm={remove}
        onCancel={() => setToDelete(null)}
      />
    </Page>
  )
}

export default TravellersPage
