import { Link } from 'react-router-dom'

import { FOOD, WALKING } from '../../lib/needs'
import type { Needs } from '../../types/planning'
import { chipClass, chosenChipClass, inputClass, labelClass, textButton } from '../ui/basics'

type Choice = Pick<Needs, 'walking' | 'food' | 'foodNote'>

interface NeedsChoiceProps {
  value: Choice
  onChange: (change: Partial<Choice>) => void
}

/** Walking limits and food, in the planning form and in the preferences. */
function NeedsChoice({ value, onChange }: NeedsChoiceProps) {
  const { walking, food, foodNote } = value
  return (
    <>
      <fieldset>
        <legend className={labelClass}>Is walking hard for somebody? (optional)</legend>
        <div className="mt-2 flex flex-wrap gap-2">
          {WALKING.map(([name, label]) => (
            <button
              key={name}
              type="button"
              aria-pressed={walking === name}
              onClick={() => onChange({ walking: walking === name ? 'NORMAL' : name })}
              className={walking === name ? chosenChipClass : chipClass}
            >
              {label}
            </button>
          ))}
        </div>
      </fieldset>
      <fieldset>
        <legend className={labelClass}>What do you eat? (optional)</legend>
        <div className="mt-2 flex flex-wrap gap-2">
          {FOOD.map(([name, label]) => {
            const chosen = food.includes(name)
            return (
              <button
                key={name}
                type="button"
                aria-pressed={chosen}
                onClick={() =>
                  onChange({ food: chosen ? food.filter((other) => other !== name) : [...food, name] })
                }
                className={chosen ? chosenChipClass : chipClass}
              >
                {label}
              </button>
            )
          })}
        </div>
        <input
          aria-label="Allergies or other food wishes"
          className={`${inputClass} mt-3`}
          maxLength={100}
          placeholder="Allergies or other wishes, like no nuts"
          value={foodNote ?? ''}
          onChange={(event) => onChange({ foodNote: event.target.value || null })}
        />
        <p className="mt-2 text-sm text-slate-600">
          We use this only for your plans.{' '}
          <Link to="/privacy" target="_blank" className={textButton}>
            Privacy policy
          </Link>
        </p>
      </fieldset>
    </>
  )
}

export default NeedsChoice
