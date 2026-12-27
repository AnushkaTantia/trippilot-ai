import { useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'

import { useAction } from '../../hooks/useAction'
import type { CreateTripRequest } from '../../types/trip'
import { inputClass, labelClass, primaryButton, Problem, secondaryButton } from '../ui/basics'
import type { TripFormValues } from './tripFormValues'

interface TripFormProps {
  initialValues: TripFormValues
  submitLabel: string
  cancelTo: string
  onSubmit: (request: CreateTripRequest) => Promise<void>
}

const STYLES: Record<string, string> = {
  Relaxed: 'Relaxed',
  Adventure: 'Adventure',
  Cultural: 'Culture',
  Luxury: 'Luxury',
  Budget: 'Low cost',
  Family: 'Family',
  // Written by the planner
  BUDGET: 'Low cost',
  STANDARD: 'Standard',
  PREMIUM: 'Luxury',
}

const PLANNER_STYLES = ['BUDGET', 'STANDARD', 'PREMIUM']

const field = `${inputClass} mt-1.5`

function TripForm({ initialValues, submitLabel, cancelTo, onSubmit }: TripFormProps) {
  const [form, setForm] = useState(initialValues)
  const action = useAction()

  function bind(name: keyof TripFormValues) {
    return {
      className: field,
      value: form[name],
      onChange: (event: { target: { value: string } }) =>
        setForm((old) => ({ ...old, [name]: event.target.value })),
    }
  }

  function submit(event: FormEvent) {
    event.preventDefault()
    void action.run(() =>
      onSubmit({
        title: form.title.trim(),
        destination: form.destination.trim(),
        country: form.country.trim() || null,
        origin: form.origin.trim() || null,
        startDate: form.startDate,
        endDate: form.endDate,
        travelerCount: Number(form.travelerCount),
        estimatedBudget: form.estimatedBudget ? Number(form.estimatedBudget) : null,
        currency: form.currency,
        travelStyle: form.travelStyle || null,
        planningRequirements: form.requirements.trim()
          ? { notes: form.requirements.trim() }
          : null,
      }),
    )
  }

  // The planner's words are offered only when the trip already has one.
  const styles = Object.entries(STYLES).filter(
    ([value]) => !PLANNER_STYLES.includes(value) || value === initialValues.travelStyle,
  )

  return (
    <form
      onSubmit={submit}
      className="grid gap-5 rounded-2xl border border-slate-200 bg-white p-6 sm:grid-cols-2 sm:p-8"
    >
      <label className={`${labelClass} sm:col-span-2`}>
        Name of the trip
        <input required maxLength={150} placeholder="Summer in Kerala" {...bind('title')} />
      </label>
      <label className={labelClass}>
        Start (optional)
        <input maxLength={150} placeholder="Bhubaneswar" {...bind('origin')} />
      </label>
      <label className={labelClass}>
        Destination
        <input required maxLength={150} placeholder="Munnar" {...bind('destination')} />
      </label>
      <label className={labelClass}>
        First day
        <input required type="date" {...bind('startDate')} />
      </label>
      <label className={labelClass}>
        Last day
        <input required type="date" min={form.startDate || undefined} {...bind('endDate')} />
      </label>
      <label className={labelClass}>
        How many people?
        <input required type="number" min="1" step="1" inputMode="numeric" {...bind('travelerCount')} />
      </label>
      <label className={labelClass}>
        Country (optional)
        <input maxLength={100} {...bind('country')} />
      </label>
      <div className="grid grid-cols-[1fr_auto] gap-3">
        <label className={labelClass}>
          Budget (optional)
          <input type="number" min="0" step="0.01" inputMode="decimal" {...bind('estimatedBudget')} />
        </label>
        <label className={labelClass}>
          Currency
          <select {...bind('currency')}>
            <option value="INR">₹ INR</option>
            <option value="USD">$ USD</option>
            <option value="EUR">€ EUR</option>
            <option value="GBP">£ GBP</option>
          </select>
        </label>
      </div>
      <label className={labelClass}>
        Style (optional)
        <select {...bind('travelStyle')}>
          <option value="">Not set</option>
          {styles.map(([value, name]) => (
            <option key={value} value={value}>
              {name}
            </option>
          ))}
        </select>
      </label>
      <label className={`${labelClass} sm:col-span-2`}>
        Notes (optional)
        <textarea
          rows={4}
          maxLength={3000}
          placeholder="Food, walking, or anything else to remember"
          {...bind('requirements')}
        />
      </label>
      <div className="space-y-5 sm:col-span-2">
        <Problem text={action.error} />
        <div className="flex flex-wrap gap-3">
          <button type="submit" disabled={action.isBusy} className={primaryButton}>
            {action.isBusy ? 'Saving...' : submitLabel}
          </button>
          <Link to={cancelTo} className={secondaryButton}>
            Cancel
          </Link>
        </div>
      </div>
    </form>
  )
}

export default TripForm
