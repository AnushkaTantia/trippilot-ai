import type { ReactNode } from 'react'

import { money, shortDate, time } from '../../lib/format'
import { TypeIcon } from './icons'

export interface DayEntry {
  key: string | number
  start: string | null
  type: string
  title: string
  note: string | null
  cost: number | null
  /** For example buttons to vote */
  extra?: ReactNode
}

/** A plan calls every long ride TRAVEL. Its title says which kind it is. */
function kindOf({ type, title }: DayEntry): string {
  if (type !== 'TRAVEL') return type
  if (/flight/i.test(title)) return 'FLIGHT'
  return /train/i.test(title) ? 'TRAIN' : type
}

interface DayCardProps {
  number: number
  title: string | null
  date: string
  weather?: string
  entries: DayEntry[]
}

/** One day of a plan as a route: every stop on one line, from morning to night. */
function DayCard({ number, title, date, weather, entries }: DayCardProps) {
  return (
    <section className="rounded-2xl border border-slate-200 bg-white p-5 sm:p-6">
      <div className="flex flex-wrap items-baseline justify-between gap-x-4 gap-y-1">
        <h3 className="text-xl font-semibold text-slate-900">
          Day {number}
          {title && `: ${title}`}
        </h3>
        <p className="text-slate-600">{shortDate(date)}</p>
      </div>
      {weather && <p className="mt-1 text-sm text-slate-600">{weather}</p>}
      {entries.length === 0 && <p className="mt-4 text-slate-600">On the way.</p>}

      <ol className="mt-5">
        {entries.map((entry, index) => (
          <li key={entry.key} className="relative flex gap-3 pb-5 last:pb-0 sm:gap-4">
            {index < entries.length - 1 && (
              <span
                aria-hidden
                className="absolute bottom-0 left-[4.55rem] top-9 w-0.5 bg-slate-200 sm:left-[4.8rem]"
              />
            )}
            <span className="w-11 shrink-0 pt-1.5 text-base tabular-nums text-slate-600">
              {entry.start && time(entry.start)}
            </span>
            <TypeIcon type={kindOf(entry)} />
            <div className="flex min-w-0 flex-1 flex-wrap justify-between gap-x-4 pt-1.5">
              <div className="min-w-0 flex-1 basis-48">
                <p className="font-medium text-slate-900">{entry.title}</p>
                {entry.note && <p className="text-sm text-slate-600">{entry.note}</p>}
                {entry.extra}
              </div>
              {entry.cost != null && entry.cost > 0 && (
                <p className="shrink-0 tabular-nums text-slate-800">{money(entry.cost)}</p>
              )}
            </div>
          </li>
        ))}
      </ol>
    </section>
  )
}

export default DayCard
