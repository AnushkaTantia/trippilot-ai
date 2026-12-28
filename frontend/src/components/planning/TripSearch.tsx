import { ChevronDown } from 'lucide-react'
import { useId, useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router-dom'

import { people } from '../../lib/format'
import { NO_AGE } from '../../lib/needs'
import { EMPTY_REQUEST, planLink } from '../../lib/planLink'
import { today } from '../../lib/trips'
import { accentButton, inputClass, labelClass, Problem } from '../ui/basics'
import TownInput from './TownInput'
import Travellers from './Travellers'

const field = `${inputClass} mt-1.5`

/** The five questions that are enough to plan a trip. */
function TripSearch() {
  const navigate = useNavigate()
  const [answers, setAnswers] = useState(EMPTY_REQUEST)
  const [isOpen, setIsOpen] = useState(false)
  const [isAgeMissing, setIsAgeMissing] = useState(false)
  const panel = useId()
  const { travelers, needs } = answers

  function change(next: Partial<typeof answers>) {
    setAnswers((old) => ({ ...old, ...next }))
  }

  function submit(event: FormEvent) {
    event.preventDefault()
    if (needs.childAges.includes(NO_AGE)) {
      setIsAgeMissing(true)
      setIsOpen(true)
      return
    }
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
      <div className="sm:col-span-2 lg:col-span-1">
        <p className={labelClass}>Travellers</p>
        <button
          type="button"
          aria-expanded={isOpen}
          aria-controls={panel}
          onClick={() => setIsOpen(!isOpen)}
          className={`${field} flex items-center justify-between gap-2 text-left`}
        >
          <span>
            <span className="sr-only">Travellers: </span>
            {people(travelers)}
          </span>
          <ChevronDown aria-hidden className={`size-5 shrink-0 ${isOpen ? 'rotate-180' : ''}`} />
        </button>
      </div>
      {isOpen && (
        <div id={panel} className="rounded-2xl bg-slate-50 px-4 py-2 sm:col-span-2 lg:col-span-5 lg:px-6">
          <Travellers
            value={{ ...needs, travelers }}
            onChange={(next) => {
              setIsAgeMissing(false)
              change({
                travelers: next.travelers,
                needs: { ...needs, seniors: next.seniors, childAges: next.childAges },
              })
            }}
          />
          {isAgeMissing && <Problem text="Please choose the age of each child." />}
        </div>
      )}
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
