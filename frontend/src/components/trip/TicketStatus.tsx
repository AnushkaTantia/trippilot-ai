import { CircleCheck, Hourglass, TriangleAlert } from 'lucide-react'

import type { TicketStatus as Status } from '../../types/trip-details'
import { inputClass, labelClass } from '../ui/basics'

const STATUSES: [Status, string][] = [
  ['CONFIRMED', 'Confirmed (CNF): we have berths or seats'],
  ['RAC', 'RAC: we can travel, but share a berth'],
  ['WAITING', 'Waiting list (WL): no place yet'],
]

const NOTES = {
  CONFIRMED: {
    icon: CircleCheck,
    colors: 'bg-emerald-50 text-emerald-900',
    title: 'Your ticket is confirmed',
    text: 'Coach and berth are on the ticket.',
  },
  RAC: {
    icon: Hourglass,
    colors: 'bg-accent-50 text-amber-950',
    title: 'RAC: you can board the train',
    text: 'Two people share one side berth and sit there. When others cancel, you may still get a whole berth. Look again on the day before.',
  },
  WAITING: {
    icon: TriangleAlert,
    colors: 'bg-red-50 text-red-900',
    title: 'You cannot travel with this ticket yet',
    text: 'You are on the waiting list. Some hours before the train leaves, the railway makes the final list. If nobody of you has a place by then, an online ticket is cancelled by itself and the money comes back, perhaps less a small fee. Do not board with it. Think of another way now, for example another train or a bus.',
  },
}

/** The words of the railway, in plain English. */
export function TicketNote({ status }: { status: Status }) {
  const { icon: Icon, colors, title, text } = NOTES[status]
  return (
    <div className={`mt-4 flex gap-3 rounded-xl p-4 ${colors}`}>
      <Icon aria-hidden className="mt-0.5 size-5 shrink-0" />
      <p>
        <strong className="block">{title}</strong>
        {text}
      </p>
    </div>
  )
}

export function TicketStatusField({ value, tickets }: { value: Status | null; tickets: number }) {
  return (
    <label className={labelClass}>
      What does your ticket say? (optional)
      <select name="ticketStatus" defaultValue={value ?? ''} className={`${inputClass} mt-1.5`}>
        <option value="">I do not know</option>
        {STATUSES.map(([status, label]) => (
          <option key={status} value={status}>
            {label}
          </option>
        ))}
      </select>
      {tickets > 1 && (
        <span className="mt-1.5 block font-normal text-slate-600">
          You have {tickets} tickets: choose the one that is worse.
        </span>
      )}
    </label>
  )
}
