import { Minus, Plus } from 'lucide-react'
import { useEffect, useRef, useState, type FormEvent } from 'react'

import { DESTINATIONS } from '../../lib/destinations'
import { EMPTY_REQUEST } from '../../lib/planLink'
import { today } from '../../lib/trips'
import type {
  Comfort,
  Interest,
  Pace,
  PlanRequest,
  Transport,
} from '../../types/planning'
import { chipClass, chosenChipClass, inputClass, labelClass, primaryButton, Problem } from '../ui/basics'
import TownInput from './TownInput'

const INTERESTS: [Interest, string][] = [
  ['BEACHES', 'Beaches'],
  ['TEMPLES', 'Temples'],
  ['HISTORY', 'History'],
  ['NATURE', 'Nature'],
  ['FUN', 'Fun'],
]

const POPULAR = DESTINATIONS.slice(0, 6).map(({ name }) => name)

const stepButton =
  'flex size-12 items-center justify-center rounded-full border border-slate-300 text-slate-800 hover:border-brand-600 hover:text-brand-700 disabled:opacity-40'

const field = `${inputClass} mt-1.5`

interface PlanFormProps {
  initial?: PlanRequest
  isBusy: boolean
  error: string | null
  onSubmit: (request: PlanRequest) => void
}

function PlanForm({ initial, isBusy, error, onSubmit }: PlanFormProps) {
  const [form, setForm] = useState<PlanRequest>(initial ?? EMPTY_REQUEST)

  const problem = useRef<HTMLDivElement>(null)

  // The form is longer than the screen, and the page has moved to its top.
  useEffect(() => {
    if (error) problem.current?.scrollIntoView({ block: 'center' })
  }, [error])

  function change<K extends keyof PlanRequest>(key: K, value: PlanRequest[K]) {
    setForm((old) => ({ ...old, [key]: value }))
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

      <div className="grid gap-4 sm:grid-cols-2">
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
        <div>
          <p className={labelClass}>How many people?</p>
          <div className="mt-1 flex items-center gap-4">
            <button
              type="button"
              aria-label="One person less"
              disabled={form.travelers <= 1}
              onClick={() => change('travelers', form.travelers - 1)}
              className={stepButton}
            >
              <Minus aria-hidden className="size-5" />
            </button>
            <span aria-live="polite" className="w-8 text-center text-xl font-semibold">
              {form.travelers}
            </span>
            <button
              type="button"
              aria-label="One person more"
              disabled={form.travelers >= 12}
              onClick={() => change('travelers', form.travelers + 1)}
              className={stepButton}
            >
              <Plus aria-hidden className="size-5" />
            </button>
          </div>
        </div>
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
      </div>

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

      <details className="rounded-xl border border-slate-200 p-4">
        <summary className="cursor-pointer text-base font-medium text-slate-800">
          More choices (you can skip these)
        </summary>
        <div className="mt-4 grid gap-4 sm:grid-cols-2">
          <label className={labelClass}>
            Travel by
            <select
              className={field}
              value={form.transport}
              onChange={(event) => change('transport', event.target.value as Transport)}
            >
              <option value="ANY">Whatever is best for me</option>
              <option value="TRAIN">Train</option>
              <option value="FLIGHT">Flight</option>
              <option value="ROAD">Road</option>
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
