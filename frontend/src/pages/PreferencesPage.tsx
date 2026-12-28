import { useCallback, useState, type FormEvent } from 'react'

import NeedsChoice from '../components/planning/NeedsChoice'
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
import { readNeeds, readPace, writeNeeds } from '../lib/needs'
import { getPreferences, savePreferences } from '../services/tripDetailsService'
import type { Pace } from '../types/planning'
import type { Preferences } from '../types/trip-details'

/** Saved in words, because the AI planner reads them too. */
const PACES: [Pace, string][] = [
  ['MODERATE', 'Normal days'],
  ['RELAXED', 'Relaxed, with time to rest'],
  ['PACKED', 'See as much as possible'],
]

function PreferencesForm({ saved }: { saved: Preferences }) {
  const token = useAuth().token ?? ''
  const action = useAction()
  const [isSaved, setIsSaved] = useState(false)
  const [form, setForm] = useState({
    travelStyle: PACES.find(([pace]) => pace === readPace(saved.travelStyle))?.[1] ?? '',
    preferredTransport: saved.preferredTransport ?? '',
    preferredBudgetLevel: saved.preferredBudgetLevel ?? '',
  })
  const [needs, setNeeds] = useState(() => readNeeds(saved))

  function change(key: keyof typeof form, value: string) {
    setForm((old) => ({ ...old, [key]: value }))
    setIsSaved(false)
  }

  function submit(event: FormEvent) {
    event.preventDefault()
    void action.run(async () => {
      await savePreferences(
        {
          travelStyle: form.travelStyle || null,
          preferredTransport: form.preferredTransport || null,
          preferredBudgetLevel: form.preferredBudgetLevel || null,
          ...writeNeeds(needs),
        },
        token,
      )
      setIsSaved(true)
    })
  }

  return (
    <form onSubmit={submit} className="space-y-5">
      <label className={labelClass}>
        How busy should each day be?
        <select
          className={`${inputClass} mt-1.5`}
          value={form.travelStyle}
          onChange={(event) => change('travelStyle', event.target.value)}
        >
          {PACES.map(([pace, text]) => (
            <option key={pace} value={text}>
              {text}
            </option>
          ))}
        </select>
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
          <option value="BUS">Bus</option>
          <option value="FLIGHT">Flight</option>
          <option value="ROAD">Cab or car</option>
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
      <NeedsChoice
        value={needs}
        onChange={(next) => {
          setNeeds((old) => ({ ...old, ...next }))
          setIsSaved(false)
        }}
      />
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
      text="We fill these in for every new trip. You can change them each time."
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
