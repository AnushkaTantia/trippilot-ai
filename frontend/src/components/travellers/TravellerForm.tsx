import { useState, type FormEvent } from 'react'

import { useAction } from '../../hooks/useAction'
import { BERTHS, GENDERS, MEALS, MONTHS, SEATS, toBirthDate } from '../../lib/travellers'
import type { Berth, Gender, Meal, Seat, Traveller, TravellerDetails } from '../../types/travellers'
import { inputClass, labelClass, primaryButton, Problem, secondaryButton } from '../ui/basics'
import Sheet from '../ui/Sheet'

const field = `${inputClass} mt-1.5`

interface WishProps {
  name: string
  label: string
  options: [string, string][]
  value?: string | null
}

function Wish({ name, label, options, value }: WishProps) {
  return (
    <label className={labelClass}>
      {label}
      <select name={name} defaultValue={value ?? ''} className={field}>
        <option value="">It does not matter</option>
        {options.map(([option, text]) => (
          <option key={option} value={option}>
            {text}
          </option>
        ))}
      </select>
    </label>
  )
}

interface TravellerFormProps {
  /** Somebody who is saved already */
  traveller?: Traveller
  saveLabel?: string
  onSave: (details: TravellerDetails) => Promise<void>
  onClose: () => void
}

/** Asks for what ticket websites ask for, and for nothing else. */
function TravellerForm({ traveller, saveLabel = 'Save', onSave, onClose }: TravellerFormProps) {
  const action = useAction()
  const [dateProblem, setDateProblem] = useState(false)
  const [year, month, day] = traveller?.birthDate.split('-').map(Number) ?? []

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const text = (name: string) => String(form.get(name) ?? '')
    const birthDate = toBirthDate(Number(text('day')), Number(text('month')), Number(text('year')))
    setDateProblem(!birthDate)
    if (!birthDate) return
    void action.run(() =>
      onSave({
        name: text('name').trim(),
        birthDate,
        gender: text('gender') as Gender,
        berth: (text('berth') || null) as Berth | null,
        seat: (text('seat') || null) as Seat | null,
        meal: (text('meal') || null) as Meal | null,
      }),
    )
  }

  return (
    <Sheet
      title={traveller ? 'Change details' : 'Add a person'}
      isBusy={action.isBusy}
      isEasyToClose={false}
      onClose={onClose}
    >
      <form onSubmit={submit} className="space-y-6">
        <label className={labelClass}>
          Full name
          <input
            name="name"
            required
            maxLength={100}
            autoComplete="off"
            defaultValue={traveller?.name}
            aria-describedby="name-hint"
            className={field}
          />
          <span id="name-hint" className="mt-1.5 block font-normal text-slate-600">
            Exactly as on the ID card. Otherwise there can be trouble at the airport or on the train.
          </span>
        </label>

        <fieldset>
          <legend className={labelClass}>Date of birth</legend>
          <div className="mt-1.5 grid grid-cols-[1fr_1.7fr_1.3fr] gap-3">
            <input
              name="day"
              type="number"
              inputMode="numeric"
              aria-label="Day"
              placeholder="Day"
              required
              min={1}
              max={31}
              defaultValue={day}
              className={inputClass}
            />
            <select
              name="month"
              aria-label="Month"
              required
              defaultValue={month ?? ''}
              className={inputClass}
            >
              <option value="" disabled>
                Month
              </option>
              {MONTHS.map((name, index) => (
                <option key={name} value={index + 1}>
                  {name}
                </option>
              ))}
            </select>
            <input
              name="year"
              type="number"
              inputMode="numeric"
              aria-label="Year"
              placeholder="Year"
              required
              min={1901}
              max={new Date().getFullYear()}
              defaultValue={year}
              className={inputClass}
            />
          </div>
          {dateProblem && (
            <p role="alert" className="mt-2 text-red-700">
              There is no such day, or it is still to come. Please check it.
            </p>
          )}
        </fieldset>

        <fieldset>
          <legend className={labelClass}>Gender, as on the ID card</legend>
          <div className="mt-2 flex flex-wrap gap-2">
            {GENDERS.map(([gender, label]) => (
              <label
                key={gender}
                className="flex min-h-11 cursor-pointer items-center gap-2.5 rounded-full border border-slate-300 bg-white px-4 py-2 has-checked:border-brand-700 has-checked:bg-brand-50"
              >
                <input
                  type="radio"
                  name="gender"
                  value={gender}
                  required
                  defaultChecked={traveller?.gender === gender}
                  className="size-4 accent-brand-700"
                />
                {label}
              </label>
            ))}
          </div>
        </fieldset>

        <fieldset>
          <legend className={labelClass}>Wishes for the journey (optional)</legend>
          <div className="mt-2 grid gap-4 sm:grid-cols-3">
            <Wish name="berth" label="On a train" options={BERTHS} value={traveller?.berth} />
            <Wish name="seat" label="On a bus or plane" options={SEATS} value={traveller?.seat} />
            <Wish name="meal" label="Meals" options={MEALS} value={traveller?.meal} />
          </div>
        </fieldset>

        <label className="flex items-start gap-3 text-slate-800">
          <input
            type="checkbox"
            required
            defaultChecked={Boolean(traveller)}
            className="mt-0.5 size-5 shrink-0 accent-brand-700"
          />
          <span>
            This is me, or this person agrees that I save their details here. For a child, I am the parent or
            have the parents&apos; permission.
          </span>
        </label>

        <Problem text={action.error} />
        <div className="flex flex-wrap gap-3">
          <button type="submit" disabled={action.isBusy} className={primaryButton}>
            {action.isBusy ? 'Saving...' : saveLabel}
          </button>
          <button type="button" disabled={action.isBusy} className={secondaryButton} onClick={onClose}>
            Go back
          </button>
        </div>
      </form>
    </Sheet>
  )
}

export default TravellerForm
