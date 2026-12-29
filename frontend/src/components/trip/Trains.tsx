import { ArrowDown, ExternalLink } from 'lucide-react'

import { changeText, timetableUrl } from '../../lib/estimates'
import { shortDate, time } from '../../lib/format'
import type { TrainRide } from '../../types/planning'
import { textButton } from '../ui/basics'

/** Opens the current timetable of each train, because ours is old and does not know the days. */
export function TrainChecks({ trains }: { trains: TrainRide[] }) {
  return trains.map((train) => (
    <a
      key={train.number}
      href={timetableUrl(train)}
      target="_blank"
      rel="noopener noreferrer"
      className={`${textButton} min-h-11 text-left`}
    >
      Check the days and times of {train.number}
      <ExternalLink aria-hidden className="size-4 shrink-0" />
      <span className="sr-only">(opens RailYatri in a new tab)</span>
    </a>
  ))
}

/** With the day, if it is not the one on which the journey starts */
const timeAfter = (first: TrainRide, value: string) =>
  value.slice(0, 10) === first.departure.slice(0, 10)
    ? time(value)
    : `${time(value)} on ${shortDate(value)}`

/** The number and name of each train, and where to change */
export function TrainNames({ trains }: { trains: TrainRide[] }) {
  return trains.map((train, index) => (
    <div key={train.number}>
      {index > 0 && (
        <p className="my-1 flex items-center gap-1.5 text-slate-700">
          <ArrowDown aria-hidden className="size-4 shrink-0" />
          {changeText(trains[index - 1], train)}
        </p>
      )}
      <p className="font-semibold text-slate-900">
        <span className="tabular-nums">{train.number}</span> {train.name}
      </p>
      {trains.length > 1 && (
        <p className="text-slate-600">
          {train.from} {timeAfter(trains[0], train.departure)}, {train.to}{' '}
          {timeAfter(trains[0], train.arrival)}
        </p>
      )}
    </div>
  ))
}
