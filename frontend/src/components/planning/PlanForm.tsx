import { useState, type FormEvent } from 'react'

import type {
  Comfort,
  Interest,
  Pace,
  PlanRequest,
  Transport,
} from '../../types/planning'
import { inputClass, primaryButton, Problem } from '../ui/basics'
import TownInput from './TownInput'

const INTERESTS: [Interest, string][] = [
  ['BEACHES', 'Beaches'],
  ['TEMPLES', 'Temples'],
  ['HISTORY', 'History'],
  ['NATURE', 'Nature'],
  ['FUN', 'Fun'],
]

const POPULAR = ['Goa', 'Puri', 'Jaipur', 'Varanasi', 'Manali', 'Kochi']

const chip =
  'rounded-full border border-slate-200 px-4 py-2 text-base text-slate-700 hover:bg-slate-50'

const stepButton =
  'h-12 w-12 rounded-full border border-slate-300 text-2xl text-slate-800 hover:bg-slate-50 disabled:opacity-40'

/** Today as the date box writes it, in the user's own time zone. */
const today = () => new Date().toLocaleDateString('en-CA')

interface PlanFormProps {
  initial?: PlanRequest
  isBusy: boolean
  error: string | null
  onSubmit: (request: PlanRequest) => void
}

function PlanForm({ initial, isBusy, error, onSubmit }: PlanFormProps) {
  const [form, setForm] = useState<PlanRequest>(
    initial ?? {
      origin: '',
      destination: '',
      startDate: '',
      endDate: '',
      travelers: 2,
      budget: null,
      transport: 'ANY',
      comfort: 'STANDARD',
      pace: 'MODERATE',
      interests: [],
    },
  )

  function change<K extends keyof PlanRequest>(key: K, value: PlanRequest[K]) {
    setForm((old) => ({ ...old, [key]: value }))
  }

  function submit(event: FormEvent) {
    event.preventDefault()
    onSubmit(form)
  }

  const label = 'block text-base font-medium text-slate-800'

  return (
    <form onSubmit={submit} className="space-y-4">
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
                className={chip}
              >
                {town}
              </button>
            ))}
          </div>
        )}
      </div>

      <div className="grid gap-4 sm:grid-cols-2">
        <label className={label}>
          When do you leave?
          <input
            type="date"
            className={`${inputClass} mt-1 text-base`}
            required
            min={today()}
            value={form.startDate}
            onChange={(event) => change('startDate', event.target.value)}
          />
        </label>
        <label className={label}>
          When do you come back?
          <input
            type="date"
            className={`${inputClass} mt-1 text-base`}
            required
            min={form.startDate || today()}
            value={form.endDate}
            onChange={(event) => change('endDate', event.target.value)}
          />
        </label>
        <div>
          <p className={label}>How many people?</p>
          <div className="mt-1 flex items-center gap-4">
            <button
              type="button"
              aria-label="One person less"
              disabled={form.travelers <= 1}
              onClick={() => change('travelers', form.travelers - 1)}
              className={stepButton}
            >
              −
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
              +
            </button>
          </div>
        </div>
        <label className={label}>
          Money you can spend, in ₹ (optional)
          <input
            type="number"
            className={`${inputClass} mt-1 text-base`}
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
        <legend className={label}>What do you like? (optional)</legend>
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
                className={`rounded-full border px-4 py-2 text-base ${
                  chosen
                    ? 'border-sky-500 bg-sky-50 font-medium text-sky-800'
                    : 'border-slate-200 text-slate-600 hover:bg-slate-50'
                }`}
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
          <label className={label}>
            Travel by
            <select
              className={`${inputClass} mt-1 text-base`}
              value={form.transport}
              onChange={(event) => change('transport', event.target.value as Transport)}
            >
              <option value="ANY">Whatever is best for me</option>
              <option value="TRAIN">Train</option>
              <option value="FLIGHT">Flight</option>
              <option value="ROAD">Road</option>
            </select>
          </label>
          <label className={label}>
            Comfort
            <select
              className={`${inputClass} mt-1 text-base`}
              value={form.comfort}
              onChange={(event) => change('comfort', event.target.value as Comfort)}
            >
              <option value="BUDGET">Low cost</option>
              <option value="STANDARD">Standard</option>
              <option value="PREMIUM">Luxury</option>
            </select>
          </label>
          <label className={label}>
            How busy should each day be?
            <select
              className={`${inputClass} mt-1 text-base`}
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

      <Problem text={error} />
      <button type="submit" disabled={isBusy} className={`${primaryButton} w-full py-3.5 text-base`}>
        {isBusy ? 'Planning your trip...' : 'Plan my trip'}
      </button>
    </form>
  )
}

export default PlanForm
