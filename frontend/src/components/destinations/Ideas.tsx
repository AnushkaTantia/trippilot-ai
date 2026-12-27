import { useState } from 'react'

import { DESTINATIONS, MONTHS, type DestinationKind } from '../../lib/destinations'
import { planLink } from '../../lib/planLink'
import { chipClass, chosenChipClass, inputClass, secondaryButton } from '../ui/basics'
import DestinationCard from './DestinationCard'

type Wish = DestinationKind | 'lowCost'

const WISHES: [Wish, string][] = [
  ['beach', 'Beaches'],
  ['mountain', 'Mountains'],
  ['history', 'Forts and palaces'],
  ['temple', 'Temples and rivers'],
  ['lowCost', 'Low cost'],
]

/** One large photo and eight small ones fill three rows. */
const FIRST = 9

interface IdeasProps {
  title: string
  text: string
}

/** Places to go, by month and by what people like. */
function Ideas({ title, text }: IdeasProps) {
  const [month, setMonth] = useState(0)
  const [wish, setWish] = useState<Wish | null>(null)
  const [showsAll, setShowsAll] = useState(false)

  const isFiltered = month > 0 || wish !== null
  const found = DESTINATIONS.filter(
    ({ months, kinds, isLowCost }) =>
      (month === 0 || months.includes(month)) &&
      (wish === null || (wish === 'lowCost' ? isLowCost : kinds.includes(wish))),
  )
  const shown = isFiltered || showsAll ? found : found.slice(0, FIRST)

  function reset() {
    setMonth(0)
    setWish(null)
  }

  return (
    <section>
      <h2 className="text-3xl font-bold tracking-tight sm:text-4xl">{title}</h2>
      <p className="mt-2 max-w-2xl text-lg text-slate-600">{text}</p>

      <div className="mt-6 flex flex-wrap items-center gap-2.5">
        <select
          aria-label="When can you go?"
          value={month}
          onChange={(event) => setMonth(Number(event.target.value))}
          className={`${inputClass} !w-auto min-w-44`}
        >
          <option value={0}>Any month</option>
          {MONTHS.map((name, index) => (
            <option key={name} value={index + 1}>
              Good in {name}
            </option>
          ))}
        </select>
        {WISHES.map(([id, label]) => (
          <button
            key={id}
            type="button"
            aria-pressed={wish === id}
            onClick={() => setWish(wish === id ? null : id)}
            className={wish === id ? chosenChipClass : chipClass}
          >
            {label}
          </button>
        ))}
      </div>

      <p role="status" className="sr-only">
        {isFiltered && `${found.length} places`}
      </p>
      {shown.length > 0 ? (
        <div className="mt-6 grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          {shown.map((destination, index) => (
            <DestinationCard
              key={destination.id}
              destination={destination}
              isLarge={!isFiltered && index === 0}
              to={planLink({ destination: destination.name })}
            />
          ))}
        </div>
      ) : (
        <div className="mt-6 rounded-2xl border border-slate-200 bg-white px-6 py-10 text-center">
          <p className="text-lg text-slate-700">
            None of our ideas fit both. You can still plan a trip to any town in India.
          </p>
          <button type="button" onClick={reset} className={`${secondaryButton} mt-5`}>
            Show all ideas
          </button>
        </div>
      )}
      {!isFiltered && !showsAll && (
        <div className="mt-6 text-center">
          <button type="button" onClick={() => setShowsAll(true)} className={secondaryButton}>
            Show more places
          </button>
        </div>
      )}
    </section>
  )
}

export default Ideas
