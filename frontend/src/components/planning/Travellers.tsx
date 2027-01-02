import { Minus, Plus } from 'lucide-react'

import { MAX_TRAVELLERS, NO_AGE } from '../../lib/needs'
import { inputClass, labelClass } from '../ui/basics'

const stepButton =
  'flex size-12 shrink-0 items-center justify-center rounded-full border border-slate-300 text-slate-800 hover:border-brand-600 hover:text-brand-700 disabled:opacity-40'

const AGES = Array.from({ length: 18 }, (_, age) => age)

export interface Party {
  travelers: number
  seniors: number
  childAges: number[]
}

interface StepperProps {
  label: string
  hint: string
  count: number
  canRemove: boolean
  canAdd: boolean
  onChange: (count: number) => void
}

function Stepper({ label, hint, count, canRemove, canAdd, onChange }: StepperProps) {
  return (
    <div role="group" aria-label={label} className="flex flex-wrap items-center justify-between gap-x-3 gap-y-2 py-3">
      <p>
        <span className="block font-medium text-slate-900">{label}</span>
        <span className="text-slate-600">{hint}</span>
      </p>
      <div className="flex items-center gap-2">
        <button
          type="button"
          aria-label={`${label}: one less`}
          disabled={!canRemove}
          onClick={() => onChange(count - 1)}
          className={stepButton}
        >
          <Minus aria-hidden className="size-5" />
        </button>
        <span aria-live="polite" className="w-8 text-center text-xl font-semibold">
          {count}
        </span>
        <button
          type="button"
          aria-label={`${label}: one more`}
          disabled={!canAdd}
          onClick={() => onChange(count + 1)}
          className={stepButton}
        >
          <Plus aria-hidden className="size-5" />
        </button>
      </div>
    </div>
  )
}

interface TravellersProps {
  value: Party
  onChange: (party: Party) => void
}

/** Adults, older people and children with their ages. Fares, rooms and tickets depend on them. */
function Travellers({ value, onChange }: TravellersProps) {
  const { travelers, seniors, childAges } = value
  const adults = travelers - seniors - childAges.length
  const canAdd = travelers < MAX_TRAVELLERS
  const hasSpareAdult = adults + seniors > 1

  function setChildren(count: number) {
    const ages = count > childAges.length ? [...childAges, NO_AGE] : childAges.slice(0, count)
    onChange({ seniors, childAges: ages, travelers: adults + seniors + ages.length })
  }

  return (
    <div className="@container">
      <div className="divide-y divide-slate-200 @3xl:grid @3xl:grid-cols-3 @3xl:gap-x-12 @3xl:divide-y-0">
        <Stepper
          label="Adults"
          hint="18 to 59 years"
          count={adults}
          canRemove={adults > 0 && hasSpareAdult}
          canAdd={canAdd}
          onChange={(count) => onChange({ ...value, travelers: travelers + count - adults })}
        />
        <Stepper
          label="Older people"
          hint="60 years and over"
          count={seniors}
          canRemove={seniors > 0 && hasSpareAdult}
          canAdd={canAdd}
          onChange={(count) =>
            onChange({ ...value, seniors: count, travelers: travelers + count - seniors })
          }
        />
        <Stepper
          label="Children"
          hint="Up to 17 years"
          count={childAges.length}
          canRemove={childAges.length > 0}
          canAdd={canAdd}
          onChange={setChildren}
        />
      </div>
      {childAges.length > 0 && (
        <div className="mt-2 grid grid-cols-2 gap-3 pb-2 @md:grid-cols-3 @3xl:grid-cols-6">
          {childAges.map((age, index) => (
            <label key={index} className={labelClass}>
              {childAges.length === 1 ? 'Age of the child' : `Age of child ${index + 1}`}
              <select
                required
                className={`${inputClass} mt-1.5`}
                value={age === NO_AGE ? '' : age}
                onChange={(event) =>
                  onChange({
                    ...value,
                    childAges: childAges.map((old, other) =>
                      other === index ? Number(event.target.value) : old,
                    ),
                  })
                }
              >
                <option value="" disabled>
                  Choose
                </option>
                {AGES.map((years) => (
                  <option key={years} value={years}>
                    {years === 0 ? 'Under 1' : years}
                  </option>
                ))}
              </select>
            </label>
          ))}
        </div>
      )}
    </div>
  )
}

export default Travellers
