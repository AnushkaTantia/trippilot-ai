import { useEffect, useRef, useState, type FormEvent } from 'react'

import { useAuth } from '../../context/AuthContext'
import { DESTINATIONS } from '../../lib/destinations'
import { EMPTY_REQUEST } from '../../lib/planLink'
import { today } from '../../lib/trips'
import type {
  Comfort,
  Interest,
  Needs,
  Pace,
  PlanRequest,
  Transport,
} from '../../types/planning'
import { chipClass, chosenChipClass, inputClass, labelClass, primaryButton, Problem } from '../ui/basics'
import NeedsChoice from './NeedsChoice'
import SavedPeople from './SavedPeople'
import TownInput from './TownInput'
import Travellers, { type Party } from './Travellers'

const INTERESTS: [Interest, string][] = [
  ['BEACHES', 'Beaches'],
  ['TEMPLES', 'Temples'],
  ['HISTORY', 'History'],
  ['NATURE', 'Nature'],
  ['FUN', 'Fun'],
]

const POPULAR = DESTINATIONS.slice(0, 6).map(({ name }) => name)

const field = `${inputClass} mt-1.5`

interface PlanFormProps {
  initial?: PlanRequest
  isBusy: boolean
  error: string | null
  onSubmit: (request: PlanRequest) => void
}

function PlanForm({ initial, isBusy, error, onSubmit }: PlanFormProps) {
  const [form, setForm] = useState<PlanRequest>(initial ?? EMPTY_REQUEST)

  const { token } = useAuth()
  const problem = useRef<HTMLDivElement>(null)

  // The form is longer than the screen, and the page has moved to its top.
  useEffect(() => {
    if (error) problem.current?.scrollIntoView({ block: 'center' })
  }, [error])

  function change<K extends keyof PlanRequest>(key: K, value: PlanRequest[K]) {
    setForm((old) => ({ ...old, [key]: value }))
  }

  function changeNeeds(needs: Partial<Needs>) {
    setForm((old) => ({ ...old, needs: { ...old.needs, ...needs } }))
  }

  function changeParty({ travelers, seniors, childAges }: Party) {
    change('travelers', travelers)
    changeNeeds({ seniors, childAges })
  }

  function submit(event: FormEvent) {
    event.preventDefault()
    onSubmit(form)
  }

  return (
    <form onSubmit={submit} className="space-y-6">
      <TownInput
        label="Where do you start?"
        placeholder="Your town or village"
        value={form.origin}
        onChange={(value) => change('origin', value)}
      />
      <div>
        <TownInput
          label="Where do you want to go?"
          placeholder="A town, or a state like Kerala"
          value={form.destination}
          onChange={(value) => change('destination', value)}
        />
        {!form.destination && (
          <div className="mt-2 flex flex-wrap gap-2" aria-label="Popular places">
            {POPULAR.map((town) => (
              <button
                key={town}
                type="button"
                onClick={() => change('destination', town)}
                className={chipClass}
              >
                {town}
              </button>
            ))}
          </div>
        )}
      </div>

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
        <label className={labelClass}>
          When do you leave?
          <input
            type="date"
            className={field}
            required
            min={today()}
            value={form.startDate}
            onChange={(event) => change('startDate', event.target.value)}
          />
        </label>
        <label className={labelClass}>
          When do you come back?
          <input
            type="date"
            className={field}
            required
            min={form.startDate || today()}
            value={form.endDate}
            onChange={(event) => change('endDate', event.target.value)}
          />
        </label>
      </div>

      <fieldset>
        <legend className={labelClass}>Who is travelling?</legend>
        {token && (
          <SavedPeople
            token={token}
            startDate={form.startDate}
            party={{ ...form.needs, travelers: form.travelers }}
            onChange={changeParty}
          />
        )}
        <Travellers value={{ ...form.needs, travelers: form.travelers }} onChange={changeParty} />
      </fieldset>

      <label className={labelClass}>
        Budget in ₹ (optional)
        <input
          type="number"
          className={field}
          min={0}
          placeholder="50000"
          value={form.budget ?? ''}
          onChange={(event) =>
            change('budget', event.target.value ? Number(event.target.value) : null)
          }
        />
      </label>

      <fieldset>
        <legend className={labelClass}>What do you like? (optional)</legend>
        <div className="mt-2 flex flex-wrap gap-2">
          {INTERESTS.map(([interest, name]) => {
            const chosen = form.interests.includes(interest)
            return (
              <button
                key={interest}
                type="button"
                aria-pressed={chosen}
                onClick={() =>
                  change(
                    'interests',
                    chosen
                      ? form.interests.filter((other) => other !== interest)
                      : [...form.interests, interest],
                  )
                }
                className={chosen ? chosenChipClass : chipClass}
              >
                {name}
              </button>
            )
          })}
        </div>
      </fieldset>

      <NeedsChoice value={form.needs} onChange={changeNeeds} />

      <details className="rounded-xl border border-slate-200 p-4">
        <summary className="cursor-pointer text-base font-medium text-slate-800">
          More choices (you can skip these)
        </summary>
        <div className="mt-4 grid grid-cols-1 gap-4 sm:grid-cols-2">
          <label className={labelClass}>
            Travel by
            <select
              className={field}
              value={form.transport}
              onChange={(event) => change('transport', event.target.value as Transport)}
            >
              <option value="ANY">Whatever is best for me</option>
              <option value="TRAIN">Train</option>
              <option value="BUS">Bus</option>
              <option value="FLIGHT">Flight</option>
              <option value="ROAD">Cab or car</option>
            </select>
          </label>
          <label className={labelClass}>
            Comfort
            <select
              className={field}
              value={form.comfort}
              onChange={(event) => change('comfort', event.target.value as Comfort)}
            >
              <option value="BUDGET">Low cost</option>
              <option value="STANDARD">Standard</option>
              <option value="PREMIUM">Luxury</option>
            </select>
          </label>
          <label className={labelClass}>
            How busy should each day be?
            <select
              className={field}
              value={form.pace}
              onChange={(event) => change('pace', event.target.value as Pace)}
            >
              <option value="RELAXED">Relaxed</option>
              <option value="MODERATE">Normal</option>
              <option value="PACKED">See as much as possible</option>
            </select>
          </label>
        </div>
      </details>

      <div ref={problem}>
        <Problem text={error} />
      </div>
      <button type="submit" disabled={isBusy} className={`${primaryButton} min-h-14 w-full text-lg`}>
        {isBusy ? 'Planning your trip...' : 'Plan my trip'}
      </button>
    </form>
  )
}

export default PlanForm
