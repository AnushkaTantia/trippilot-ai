import { Check } from 'lucide-react'
import { useCallback, useState } from 'react'

import { useLoad } from '../../hooks/useLoad'
import { MAX_TRAVELLERS } from '../../lib/needs'
import { ageOn } from '../../lib/travellers'
import { today } from '../../lib/trips'
import { getTravellers } from '../../services/travellerService'
import { chipClass, chosenChipClass } from '../ui/basics'
import type { Party } from './Travellers'

interface SavedPeopleProps {
  token: string
  /** Fares count the age on the day of travel. */
  startDate: string
  party: Party
  onChange: (party: Party) => void
}

/** Counts adults, older people and children from the people whom somebody saved. */
function SavedPeople({ token, startDate, party, onChange }: SavedPeopleProps) {
  const load = useCallback(() => getTravellers(token), [token])
  const saved = useLoad(load).data ?? []
  const [chosen, setChosen] = useState<number[]>([])
  // What the last tap here led to. When somebody changes the numbers below, nobody is chosen any more.
  const [counted, setCounted] = useState<Party | null>(null)
  const current =
    counted?.travelers === party.travelers &&
    counted.seniors === party.seniors &&
    counted.childAges.join() === party.childAges.join()
      ? chosen
      : []

  if (saved.length === 0) return null

  function toggle(id: number) {
    const next = current.includes(id) ? current.filter((other) => other !== id) : [...current, id]
    const ages = saved
      .filter((person) => next.includes(person.id))
      .map(({ birthDate }) => ageOn(birthDate, startDate || today()))
    const result = {
      travelers: Math.max(1, ages.length),
      seniors: ages.filter((age) => age >= 60).length,
      childAges: ages.filter((age) => age < 18),
    }
    setChosen(next)
    setCounted(result)
    onChange(result)
  }

  return (
    <div className="mt-2" role="group" aria-label="People you saved">
      <p className="text-slate-600">Tap who comes along, or count below.</p>
      <div className="mt-2 flex flex-wrap gap-2">
        {saved.map(({ id, name }) => {
          const isChosen = current.includes(id)
          return (
            <button
              key={id}
              type="button"
              aria-pressed={isChosen}
              disabled={!isChosen && current.length >= MAX_TRAVELLERS}
              onClick={() => toggle(id)}
              className={`${isChosen ? chosenChipClass : chipClass} flex max-w-full items-center gap-1.5`}
            >
              {isChosen && <Check aria-hidden className="size-4 shrink-0" />}
              <span className="truncate">{name}</span>
            </button>
          )
        })}
      </div>
    </div>
  )
}

export default SavedPeople
