
import { useState, type FormEvent } from 'react'
import type { CreateTripRequest } from '../../types/trip'

export interface TripFormValues {
  title: string
  destination: string
  country: string
  origin: string
  startDate: string
  endDate: string
  travelerCount: string
  estimatedBudget: string
  currency: string
  travelStyle: string
  requirements: string
}

interface TripFormProps {
  initialValues: TripFormValues
  submitLabel: string
  submittingLabel: string
  isSubmitting: boolean
  onSubmit: (request: CreateTripRequest) => Promise<void>
}

export const emptyTripForm: TripFormValues = {
  title: '',
  destination: '',
  country: '',
  origin: '',
  startDate: '',
  endDate: '',
  travelerCount: '1',
  estimatedBudget: '',
  currency: 'INR',
  travelStyle: '',
  requirements: '',
}

export function tripToFormValues(
  trip: {
    title: string
    destination: string
    country: string | null
    origin: string | null
    startDate: string
    endDate: string
    travelerCount: number
    estimatedBudget: number | null
    currency: string | null
    travelStyle: string | null
    planningRequirements: Record<string, unknown> | null
  },
): TripFormValues {
  const savedNotes = trip.planningRequirements?.notes

  return {
    title: trip.title,
    destination: trip.destination,
    country: trip.country ?? '',
    origin: trip.origin ?? '',
    startDate: trip.startDate,
    endDate: trip.endDate,
    travelerCount: String(trip.travelerCount),
    estimatedBudget:
      trip.estimatedBudget == null ? '' : String(trip.estimatedBudget),
    currency: trip.currency ?? 'INR',
    travelStyle: trip.travelStyle ?? '',
    requirements:
      typeof savedNotes === 'string' ? savedNotes : '',
  }
}

function TripForm({
  initialValues,
  submitLabel,
  submittingLabel,
  isSubmitting,
  onSubmit,
}: TripFormProps) {
  const [form, setForm] = useState(initialValues)
  const [error, setError] = useState<string | null>(null)

  function updateField(field: keyof TripFormValues, value: string) {
    setForm((current) => ({ ...current, [field]: value }))
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setError(null)

    if (form.endDate < form.startDate) {
      setError('The return date cannot be before the departure date.')
      return
    }

    const travelerCount = Number(form.travelerCount)
    const budget =
      form.estimatedBudget.trim() === ''
        ? null
        : Number(form.estimatedBudget)

    if (!Number.isInteger(travelerCount) || travelerCount < 1) {
      setError('Please enter a valid number of travellers.')
      return
    }

    if (budget !== null && (!Number.isFinite(budget) || budget < 0)) {
      setError('Please enter a valid non-negative budget.')
      return
    }

    const request: CreateTripRequest = {
      title: form.title.trim(),
      destination: form.destination.trim(),
      country: form.country.trim() || null,
      origin: form.origin.trim() || null,
      startDate: form.startDate,
      endDate: form.endDate,
      travelerCount,
      estimatedBudget: budget,
      currency: budget === null ? null : form.currency,
      travelStyle: form.travelStyle || null,
      planningRequirements: form.requirements.trim()
        ? { notes: form.requirements.trim() }
        : null,
    }

    try {
      await onSubmit(request)
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : 'Unable to save your trip. Please try again.',
      )
    }
  }

  const inputClass =
    'mt-2 w-full rounded-xl border border-slate-200 bg-white px-4 py-3 text-sm text-slate-900 outline-none transition placeholder:text-slate-400 focus:border-sky-500 focus:ring-2 focus:ring-sky-100'

  const labelClass = 'text-sm font-medium text-slate-700'

  return (
    <form
      onSubmit={handleSubmit}
      className="space-y-8 rounded-2xl border border-slate-200 bg-white p-6 shadow-sm sm:p-8"
    >
      {error && (
        <div
          role="alert"
          className="rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700"
        >
          {error}
        </div>
      )}

      <section>
        <h2 className="text-lg font-semibold text-slate-900">
          Trip information
        </h2>
        <p className="mt-1 text-sm text-slate-500">
          Give your journey a name and choose where you are going.
        </p>

        <div className="mt-6 grid gap-5 sm:grid-cols-2">
          <label className={`${labelClass} sm:col-span-2`}>
            Trip name *
            <input
              required
              maxLength={150}
              value={form.title}
              onChange={(e) => updateField('title', e.target.value)}
              placeholder="e.g. Summer vacation in Kerala"
              className={inputClass}
            />
          </label>

          <label className={labelClass}>
            Destination *
            <input
              required
              maxLength={150}
              value={form.destination}
              onChange={(e) => updateField('destination', e.target.value)}
              placeholder="e.g. Munnar"
              className={inputClass}
            />
          </label>

          <label className={labelClass}>
            Country
            <input
              maxLength={100}
              value={form.country}
              onChange={(e) => updateField('country', e.target.value)}
              placeholder="e.g. India"
              className={inputClass}
            />
          </label>

          <label className={`${labelClass} sm:col-span-2`}>
            Starting location
            <input
              maxLength={150}
              value={form.origin}
              onChange={(e) => updateField('origin', e.target.value)}
              placeholder="e.g. Bhubaneswar"
              className={inputClass}
            />
          </label>
        </div>
      </section>

      <div className="border-t border-slate-100" />

      <section>
        <h2 className="text-lg font-semibold text-slate-900">
          Dates and travellers
        </h2>

        <div className="mt-6 grid gap-5 sm:grid-cols-2">
          <label className={labelClass}>
            Departure date *
            <input
              required
              type="date"
              value={form.startDate}
              onChange={(e) => updateField('startDate', e.target.value)}
              className={inputClass}
            />
          </label>

          <label className={labelClass}>
            Return date *
            <input
              required
              type="date"
              min={form.startDate || undefined}
              value={form.endDate}
              onChange={(e) => updateField('endDate', e.target.value)}
              className={inputClass}
            />
          </label>

          <label className={labelClass}>
            Number of travellers *
            <input
              required
              type="number"
              min="1"
              step="1"
              value={form.travelerCount}
              onChange={(e) => updateField('travelerCount', e.target.value)}
              className={inputClass}
            />
          </label>
        </div>
      </section>

      <div className="border-t border-slate-100" />

      <section>
        <h2 className="text-lg font-semibold text-slate-900">
          Budget and travel preferences
        </h2>

        <div className="mt-6 grid gap-5 sm:grid-cols-2">
          <label className={labelClass}>
            Estimated budget
            <input
              type="number"
              min="0"
              step="0.01"
              value={form.estimatedBudget}
              onChange={(e) => updateField('estimatedBudget', e.target.value)}
              placeholder="e.g. 50000"
              className={inputClass}
            />
          </label>

          <label className={labelClass}>
            Currency
            <select
              value={form.currency}
              onChange={(e) => updateField('currency', e.target.value)}
              className={inputClass}
              disabled={!form.estimatedBudget.trim()}
            >
              <option value="INR">INR – Indian Rupee</option>
              <option value="USD">USD – US Dollar</option>
              <option value="EUR">EUR – Euro</option>
              <option value="GBP">GBP – British Pound</option>
            </select>
          </label>

          <label className={`${labelClass} sm:col-span-2`}>
            Travel style
            <select
              value={form.travelStyle}
              onChange={(e) => updateField('travelStyle', e.target.value)}
              className={inputClass}
            >
              <option value="">Select a travel style</option>
              <option value="Relaxed">Relaxed</option>
              <option value="Adventure">Adventure</option>
              <option value="Cultural">Cultural</option>
              <option value="Luxury">Luxury</option>
              <option value="Budget">Budget</option>
              <option value="Family">Family</option>
            </select>
          </label>

          <label className={`${labelClass} sm:col-span-2`}>
            Additional requirements
            <textarea
              rows={4}
              maxLength={3000}
              value={form.requirements}
              onChange={(e) => updateField('requirements', e.target.value)}
              placeholder="Tell us about your interests, preferences, dietary requirements, mobility considerations, or anything else relevant to your journey..."
              className={inputClass}
            />
            <span className="mt-1 block text-right text-xs font-normal text-slate-400">
              {form.requirements.length}/3000
            </span>
          </label>
        </div>
      </section>

      <div className="flex justify-end border-t border-slate-100 pt-6">
        <button
          type="submit"
          disabled={isSubmitting}
          className="rounded-xl bg-slate-900 px-6 py-3 text-sm font-semibold text-white transition hover:bg-slate-700 disabled:cursor-not-allowed disabled:opacity-60"
        >
          {isSubmitting ? submittingLabel : submitLabel}
        </button>
      </div>
    </form>
  )
}

export default TripForm
