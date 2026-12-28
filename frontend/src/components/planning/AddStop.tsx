import { Plus } from 'lucide-react'
import { useId, useState, type FormEvent, type ReactNode } from 'react'

import { useLoad } from '../../hooks/useLoad'
import type { ChoiceActions } from '../../lib/choices'
import type { DayPlan, DayStop, Interest, TripPlaces } from '../../types/planning'
import {
  chipClass,
  chosenChipClass,
  Hint,
  inputClass,
  labelClass,
  Loading,
  primaryButton,
  Problem,
  secondaryButton,
  textButton,
} from '../ui/basics'
import { OptionList } from './OptionControls'

type Tab = 'SIGHT' | 'MEAL' | 'EVENT'

const TABS: [Tab, string][] = [
  ['SIGHT', 'A sight'],
  ['MEAL', 'Lunch or dinner'],
  ['EVENT', 'Something of our own'],
]

const KINDS: [Interest, string][] = [
  ['HISTORY', 'History'],
  ['TEMPLES', 'Temples'],
  ['NATURE', 'Nature'],
  ['BEACHES', 'Beaches'],
  ['FUN', 'Fun'],
]

const stop = (part: Pick<DayStop, 'kind' | 'title'> & Partial<DayStop>): DayStop => ({
  placeId: null,
  start: null,
  minutes: null,
  ...part,
  title: part.title.slice(0, 100),
})

const matches = (name: string, search: string) =>
  name.toLowerCase().includes(search.trim().toLowerCase())

function Row({ name, children, button }: { name: string; children: ReactNode; button: ReactNode }) {
  return (
    <li className="flex flex-wrap items-center justify-between gap-3 border-t border-slate-100 pt-4 first:border-0 first:pt-0">
      <div className="min-w-0 flex-1 basis-52">
        <h4 className="font-semibold text-slate-900">{name}</h4>
        <div className="text-sm text-slate-600">{children}</div>
      </div>
      {button}
    </li>
  )
}

function AddButton({ name, onAdd }: { name: string; onAdd: () => void }) {
  return (
    <button type="button" aria-label={`Add ${name}`} onClick={onAdd} className={secondaryButton}>
      <Plus aria-hidden className="size-4.5" />
      Add
    </button>
  )
}

interface ListProps {
  places: TripPlaces
  onAdd: (stop: DayStop) => void
}

function Sights({ places, days, date, onAdd }: ListProps & Pick<AddStopProps, 'days' | 'date'>) {
  const [search, setSearch] = useState('')
  const [kind, setKind] = useState<Interest | null>(null)
  const kinds = KINDS.filter(([value]) => places.sights.some((sight) => sight.kinds.includes(value)))
  const shown = places.sights.filter(
    (sight) => matches(sight.name, search) && (!kind || sight.kinds.includes(kind)),
  )
  const dayWith = (id: string) =>
    days.findIndex(({ stops }) => stops.some(({ placeId }) => placeId === id)) + 1

  return (
    <>
      <label className={labelClass}>
        Search
        <input
          type="search"
          value={search}
          onChange={(event) => setSearch(event.target.value)}
          placeholder="The name of a sight"
          className={`${inputClass} mt-1.5`}
        />
      </label>
      {kinds.length > 1 && (
        <div role="group" aria-label="Show only" className="flex flex-wrap gap-2">
          {kinds.map(([value, label]) => (
            <button
              key={value}
              type="button"
              aria-pressed={kind === value}
              onClick={() => setKind(kind === value ? null : value)}
              className={`${kind === value ? chosenChipClass : chipClass} min-h-11`}
            >
              {label}
            </button>
          ))}
        </div>
      )}
      {shown.length === 0 && (
        <Hint>We do not know this one. You can add it as &ldquo;Something of our own&rdquo;.</Hint>
      )}
      <OptionList key={`${search}-${kind}`}>
        {shown.map((sight) => {
          const day = dayWith(sight.id)
          return (
            <Row
              key={sight.id}
              name={sight.name}
              button={
                day > 0 ? (
                  <span className="text-slate-600">On day {day}</span>
                ) : (
                  <AddButton
                    name={sight.name}
                    onAdd={() => onAdd(stop({ kind: 'VISIT', placeId: sight.id, title: sight.name }))}
                  />
                )
              }
            >
              {sight.closedOn.includes(date) && (
                <p className="font-semibold text-red-700">Closed on this day</p>
              )}
              <p>{sight.note}</p>
              <p>{sight.kilometres} km from the centre</p>
            </Row>
          )
        })}
      </OptionList>
    </>
  )
}

function Meals({ places, onAdd }: ListProps) {
  return (
    <OptionList>
      {[
        <Row
          key="lunch"
          name="Lunch nearby"
          button={
            <AddButton name="lunch" onAdd={() => onAdd(stop({ kind: 'LUNCH', title: 'Lunch nearby' }))} />
          }
        >
          Wherever you are around noon
        </Row>,
        ...places.restaurants.map((restaurant) => (
          <Row
            key={restaurant.id}
            name={`Dinner at ${restaurant.name}`}
            button={
              <AddButton
                name={`dinner at ${restaurant.name}`}
                onAdd={() =>
                  onAdd(
                    stop({
                      kind: 'DINNER',
                      placeId: restaurant.id,
                      title: `Dinner at ${restaurant.name}`,
                    }),
                  )
                }
              />
            }
          >
            {restaurant.note && <p>{restaurant.note}</p>}
            <p>{restaurant.kilometres} km from the centre</p>
          </Row>
        )),
      ]}
    </OptionList>
  )
}

function OwnEvent({ onAdd }: Pick<ListProps, 'onAdd'>) {
  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const title = String(form.get('title')).trim()
    if (!title) return
    onAdd(
      stop({
        kind: 'EVENT',
        title,
        start: String(form.get('start')) || null,
        minutes: Number(form.get('minutes')),
      }),
    )
  }

  return (
    <form onSubmit={submit} className="space-y-4">
      <label className={labelClass}>
        What do you do?
        <input
          name="title"
          required
          maxLength={100}
          autoComplete="off"
          placeholder="For example: visit Aunt Meera"
          className={`${inputClass} mt-1.5`}
        />
      </label>
      <div className="grid gap-4 sm:grid-cols-2">
        <label className={labelClass}>
          Start (optional)
          <input name="start" type="time" className={`${inputClass} mt-1.5`} />
        </label>
        <label className={labelClass}>
          How long
          <select name="minutes" defaultValue="60" className={`${inputClass} mt-1.5`}>
            <option value="30">30 min</option>
            <option value="60">1 h</option>
            <option value="120">2 h</option>
            <option value="180">3 h</option>
            <option value="300">5 h</option>
          </select>
        </label>
      </div>
      <p className="text-sm text-slate-600">
        We do not know where it is, so plan the way there in the time you give.
      </p>
      <button type="submit" className={primaryButton}>
        Add this
      </button>
    </form>
  )
}

interface AddStopProps {
  date: string
  /** All days, to show what is planned already */
  days: DayPlan[]
  load: ChoiceActions['loadPlaces']
  onAdd: (stop: DayStop) => void
  onClose: () => void
}

/** Finds something to add to a day. */
function AddStop({ date, days, load, onAdd, onClose }: AddStopProps) {
  const id = useId()
  const [tab, setTab] = useState<Tab>('SIGHT')
  const [loadOnce] = useState(() => load)
  const places = useLoad(loadOnce)

  return (
    <section aria-labelledby={id} className="space-y-4 rounded-2xl border border-brand-600 bg-white p-4 sm:p-5">
      <div className="flex items-center justify-between gap-3">
        <h3 id={id} className="text-lg font-semibold text-slate-900">
          What do you want to add?
        </h3>
        <button type="button" onClick={onClose} className={`${textButton} min-h-11`}>
          Close
        </button>
      </div>
      <div role="group" aria-label="What to add" className="flex flex-wrap gap-2">
        {TABS.map(([value, label]) => (
          <button
            key={value}
            type="button"
            aria-pressed={tab === value}
            onClick={() => setTab(value)}
            className={`${tab === value ? chosenChipClass : chipClass} min-h-11`}
          >
            {label}
          </button>
        ))}
      </div>
      {tab === 'EVENT' ? (
        <OwnEvent onAdd={onAdd} />
      ) : !places.data ? (
        places.error ? (
          <Problem text={places.error} onRetry={places.reload} />
        ) : (
          <Loading cards={2} />
        )
      ) : tab === 'SIGHT' ? (
        <Sights places={places.data} days={days} date={date} onAdd={onAdd} />
      ) : (
        <Meals places={places.data} onAdd={onAdd} />
      )}
    </section>
  )
}

export default AddStop
