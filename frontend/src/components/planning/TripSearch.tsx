import { useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router-dom'

import { people } from '../../lib/format'
import { EMPTY_REQUEST, planLink } from '../../lib/planLink'
import { today } from '../../lib/trips'
import { accentButton, inputClass, labelClass } from '../ui/basics'
import TownInput from './TownInput'

const field = `${inputClass} mt-1.5`

/** The five questions that are enough to plan a trip. */
function TripSearch() {
  const navigate = useNavigate()
  const [answers, setAnswers] = useState(EMPTY_REQUEST)

  function change(next: Partial<typeof answers>) {
    setAnswers((old) => ({ ...old, ...next }))
  }

  function submit(event: FormEvent) {
    event.preventDefault()
    navigate(planLink(answers))
  }

  return (
    <form
      onSubmit={submit}
      aria-label="Plan a trip"
      className="grid gap-4 rounded-3xl bg-white p-5 text-slate-900 shadow-2xl sm:grid-cols-2 sm:p-6 lg:grid-cols-[1.3fr_1.3fr_1fr_1fr_0.9fr]"
    >
      <TownInput
        label="From"
        placeholder="Your town or village"
        value={answers.origin}
        onChange={(origin) => change({ origin })}
      />
      <TownInput
        label="To"
        placeholder="A town, or a state like Kerala"
        value={answers.destination}
        onChange={(destination) => change({ destination })}
      />
      <label className={labelClass}>
        Leave on
        <input
          type="date"
          required
          min={today()}
          value={answers.startDate}
          onChange={(event) => change({ startDate: event.target.value })}
          className={field}
        />
      </label>
      <label className={labelClass}>
        Come back on
        <input
          type="date"
          required
          min={answers.startDate || today()}
          value={answers.endDate}
          onChange={(event) => change({ endDate: event.target.value })}
          className={field}
        />
      </label>
      <label className={labelClass}>
        Travellers
        <select
          value={answers.travelers}
          onChange={(event) => change({ travelers: Number(event.target.value) })}
          className={field}
        >
          {Array.from({ length: 12 }, (_, index) => (
            <option key={index} value={index + 1}>
              {people(index + 1)}
            </option>
          ))}
        </select>
      </label>
      <div className="flex flex-wrap items-center justify-between gap-x-6 gap-y-3 sm:col-span-2 lg:col-span-5">
        <p className="text-slate-600">Free, and no account needed. Nothing is booked until you book it yourself.</p>
        <button
          type="submit"
          className={`${accentButton} min-h-14 w-full px-10 text-lg sm:ml-auto sm:w-auto`}
        >
          Plan my trip
        </button>
      </div>
    </form>
  )
}

export default TripSearch
