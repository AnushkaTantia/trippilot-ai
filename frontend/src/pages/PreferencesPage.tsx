import { useCallback, useState, type FormEvent } from 'react'

import {
  Card,
  Hint,
  inputClass,
  primaryButton,
  Problem,
} from '../components/ui/basics'
import { useAuth } from '../context/AuthContext'
import { useAction } from '../hooks/useAction'
import { useLoad } from '../hooks/useLoad'
import { getPreferences, savePreferences } from '../services/tripDetailsService'
import type { Preferences } from '../types/trip-details'

const toList = (text: string) =>
  text.split(',').map((part) => part.trim()).filter(Boolean)

function PreferencesForm({ saved }: { saved: Preferences }) {
  const token = useAuth().token ?? ''
  const action = useAction()
  const [isSaved, setIsSaved] = useState(false)
  const [form, setForm] = useState({
    travelStyle: saved.travelStyle ?? '',
    preferredTransport: saved.preferredTransport ?? '',
    preferredBudgetLevel: saved.preferredBudgetLevel ?? '',
    dietary: saved.dietary.join(', '),
    accessibility: saved.accessibility.join(', '),
  })

  function change(key: keyof typeof form, value: string) {
    setForm((old) => ({ ...old, [key]: value }))
    setIsSaved(false)
  }

  function submit(event: FormEvent) {
    event.preventDefault()
    void action.run(async () => {
      await savePreferences(
        {
          travelStyle: form.travelStyle.trim() || null,
          preferredTransport: form.preferredTransport || null,
          preferredBudgetLevel: form.preferredBudgetLevel || null,
          dietary: toList(form.dietary),
          accessibility: toList(form.accessibility),
        },
        token,
      )
      setIsSaved(true)
    })
  }

  const label = 'block text-sm font-medium text-slate-700'

  return (
    <form onSubmit={submit} className="space-y-4">
      <label className={label}>
        How do you like to travel?
        <input
          className={`${inputClass} mt-1`}
          maxLength={50}
          placeholder="Slow and relaxed"
          value={form.travelStyle}
          onChange={(event) => change('travelStyle', event.target.value)}
        />
      </label>
      <label className={label}>
        Preferred transport
        <select
          className={`${inputClass} mt-1`}
          value={form.preferredTransport}
          onChange={(event) => change('preferredTransport', event.target.value)}
        >
          <option value="">No preference</option>
          <option value="TRAIN">Train</option>
          <option value="FLIGHT">Flight</option>
          <option value="ROAD">Road</option>
        </select>
      </label>
      <label className={label}>
        Usual comfort
        <select
          className={`${inputClass} mt-1`}
          value={form.preferredBudgetLevel}
          onChange={(event) => change('preferredBudgetLevel', event.target.value)}
        >
          <option value="">No preference</option>
          <option value="BUDGET">Budget</option>
          <option value="STANDARD">Standard</option>
          <option value="PREMIUM">Premium</option>
        </select>
      </label>
      <label className={label}>
        Food needs, separated by commas
        <input
          className={`${inputClass} mt-1`}
          placeholder="Vegetarian, no nuts"
          value={form.dietary}
          onChange={(event) => change('dietary', event.target.value)}
        />
      </label>
      <label className={label}>
        Accessibility needs, separated by commas
        <input
          className={`${inputClass} mt-1`}
          placeholder="Step-free access"
          value={form.accessibility}
          onChange={(event) => change('accessibility', event.target.value)}
        />
      </label>
      <Problem text={action.error} />
      <button type="submit" className={primaryButton} disabled={action.isBusy}>
        {isSaved ? 'Saved' : 'Save preferences'}
      </button>
    </form>
  )
}

function PreferencesPage() {
  const token = useAuth().token ?? ''
  const load = useCallback(() => getPreferences(token), [token])
  const { data, error } = useLoad(load)

  return (
    <div className="mx-auto max-w-xl">
      <h1 className="text-2xl font-bold text-slate-900">Travel preferences</h1>
      <p className="mb-6 mt-1 text-sm text-slate-500">
        The AI planner uses these unless you tell it otherwise.
      </p>
      <Card>
        {data ? <PreferencesForm saved={data} /> : <Hint>{error ?? 'Loading...'}</Hint>}
      </Card>
    </div>
  )
}

export default PreferencesPage
