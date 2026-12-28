import type { FormEvent } from 'react'

import { OWN } from '../../lib/choices'
import type { PlanRequest } from '../../types/planning'
import { inputClass, labelClass, secondaryButton } from '../ui/basics'

interface OwnWayProps {
  /** Or the way back */
  isThere: boolean
  request: PlanRequest
  onChoose: (time: string) => void
}

/** For people who have a ticket or a car. The days are planned around their time. */
function OwnWay({ isThere, request, onChoose }: OwnWayProps) {
  const { startDate, endDate, choices } = request
  const time = isThere
    ? (choices.arriveAt ?? `${startDate}T12:00`)
    : (choices.leaveAt ?? `${endDate}T15:00`)
  const isOwn = (isThere ? choices.outbound : choices.inbound) === OWN

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    onChoose(String(new FormData(event.currentTarget).get('time')))
  }

  return (
    <form onSubmit={submit} className="rounded-2xl border border-slate-200 bg-white p-5">
      <h3 className="text-lg font-semibold text-slate-900">Do you have a ticket or your own car?</h3>
      <p className="mt-1 text-slate-600">
        Tell us the time, and we plan your days around it.
      </p>
      <div className="mt-4 flex flex-wrap items-end gap-3">
        <label className={`${labelClass} min-w-0 flex-1 basis-60`}>
          {isThere ? 'When do you get there?' : 'When do you leave?'}
          <input
            name="time"
            type="datetime-local"
            required
            defaultValue={time.slice(0, 16)}
            min={`${startDate}T00:00`}
            max={`${endDate}T23:59`}
            className={`${inputClass} mt-1.5`}
          />
        </label>
        <button type="submit" className={secondaryButton}>
          {isOwn ? 'Change the time' : 'We have our own way'}
        </button>
      </div>
    </form>
  )
}

export default OwnWay
