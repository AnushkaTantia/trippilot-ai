import { useCallback, useState, type FormEvent } from 'react'

import {
  Card,
  inputClass,
  labelClass,
  Loading,
  Page,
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

  return (
    <form onSubmit={submit} className="space-y-5">
      <label className={labelClass}>
        How do you like to travel?
        <input
          className={`${inputClass} mt-1.5`}
          maxLength={50}
          placeholder="Slow and relaxed"
          value={form.travelStyle}
          onChange={(event) => change('travelStyle', event.target.value)}
        />
      </label>
      <label className={labelClass}>
        Preferred transport
        <select
          className={`${inputClass} mt-1.5`}
          value={form.preferredTransport}
          onChange={(event) => change('preferredTransport', event.target.value)}
        >
          <option value="">No preference</option>
          <option value="TRAIN">Train</option>
          <option value="FLIGHT">Flight</option>
          <option value="ROAD">Road</option>
        </select>
      </label>
      <label className={labelClass}>
        Usual comfort
        <select
          className={`${inputClass} mt-1.5`}
          value={form.preferredBudgetLevel}
          onChange={(event) => change('preferredBudgetLevel', event.target.value)}
        >
          <option value="">No preference</option>
          <option value="BUDGET">Low cost</option>
          <option value="STANDARD">Standard</option>
          <option value="PREMIUM">Luxury</option>
        </select>
      </label>
      <label className={labelClass}>
        Food needs, separated by commas
        <input
          className={`${inputClass} mt-1.5`}
          placeholder="Vegetarian, no nuts"
          value={form.dietary}
          onChange={(event) => change('dietary', event.target.value)}
        />
      </label>
      <label className={labelClass}>
        Accessibility needs, separated by commas
        <input
          className={`${inputClass} mt-1.5`}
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
  const { data, error, reload } = useLoad(load)

  return (
    <Page
      title="Travel preferences"
      text="The AI planner uses these unless you tell it otherwise."
      isNarrow
    >
      <Problem text={error} onRetry={reload} />
      {!data && !error && <Loading />}
      {data && (
        <Card>
          <PreferencesForm saved={data} />
        </Card>
      )}
    </Page>
  )
}

export default PreferencesPage
