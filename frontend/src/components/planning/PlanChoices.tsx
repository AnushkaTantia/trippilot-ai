import { useEffect, useRef, useState } from 'react'

import { useAction } from '../../hooks/useAction'
import {
  hasOwnCar,
  itemOf,
  OWN,
  withOwnCar,
  type ChoiceActions,
  type ChoicePart,
} from '../../lib/choices'
import { money, shortDate, time } from '../../lib/format'
import { kindOf } from '../../lib/tripDays'
import type { Choices, Skip, TripPlan } from '../../types/planning'
import { TypeIcon } from '../trip/icons'
import { Card, chipClass, chosenChipClass, Notice, Problem, secondaryButton } from '../ui/basics'
import CompareDialog from './CompareDialog'

interface PlanChoicesProps {
  plan: TripPlan
  actions: ChoiceActions
  /** The part that is being compared. Also opened from the days of the plan. */
  open: ChoicePart | null
  onOpen: (part: ChoicePart | null) => void
}

const PARTS: [ChoicePart, string][] = [
  ['outbound', 'Way there'],
  ['inbound', 'Way back'],
  ['hotel', 'Hotel'],
]

function difference(before: number, after: number) {
  if (Math.round(before) === Math.round(after)) return 'It costs the same as before.'
  return `It costs ${money(Math.abs(after - before))} ${after < before ? 'less' : 'more'} than before.`
}

/** The biggest parts of the trip in one place, to compare them, change them or leave them out. */
function PlanChoices({ plan, actions, open, onOpen }: PlanChoicesProps) {
  const { choices } = plan.request
  const { isBusy, error, run } = useAction()
  // The price before the last change, to say what the change means
  const [before, setBefore] = useState<number | null>(null)
  const message = useRef<HTMLDivElement>(null)

  // The change can start further down, in the days of the plan.
  useEffect(() => {
    if (before !== null) message.current?.scrollIntoView({ block: 'center' })
  }, [before])

  function save(changed: Choices) {
    void run(async () => {
      setBefore(null)
      await actions.save(changed)
      setBefore(plan.total)
      onOpen(null)
    })
  }

  const toggleSkip = (part: Skip) =>
    save({
      ...choices,
      skip: choices.skip.includes(part)
        ? choices.skip.filter((other) => other !== part)
        : [...choices.skip, part],
    })

  const isDriving = hasOwnCar(choices)
  const ownParts: [label: string, isChosen: boolean, toggle: () => void][] = [
    ['We go in our own car', isDriving, () => save(withOwnCar(choices, !isDriving))],
    [
      'We have a place to stay',
      choices.hotel === OWN,
      () => save({ ...choices, hotel: choices.hotel === OWN ? null : OWN }),
    ],
    ...(isDriving
      ? []
      : [['We need no cabs', choices.skip.includes('CABS'), () => toggleSkip('CABS')] as [string, boolean, () => void]]),
    ['Leave out food', choices.skip.includes('FOOD'), () => toggleSkip('FOOD')],
  ]

  return (
    <Card title="Travel and hotel">
      <ul className="-mt-2 divide-y divide-slate-100">
        {PARTS.map(([part, label]) => {
          const item = itemOf(plan, part)
          if (!item) return null
          return (
            <li key={part} className="flex flex-wrap items-center gap-x-4 gap-y-3 py-4 sm:flex-nowrap">
              <TypeIcon type={kindOf(item)} isLarge />
              <div className="min-w-0 flex-1 basis-48">
                <p className="text-sm font-medium text-slate-600">{label}</p>
                <p className="text-lg font-semibold leading-snug text-slate-900">
                  {item.title.replace(/^Check in at /, '')}
                </p>
                <p className="text-slate-600">
                  {shortDate(item.start)}, {time(item.start)}
                  {item.cost > 0 && `, about ${money(item.cost)}`}
                </p>
              </div>
              <button
                type="button"
                disabled={isBusy}
                aria-label={`Compare and change: ${label}`}
                onClick={() => onOpen(part)}
                className={`${secondaryButton} w-full sm:w-auto`}
              >
                Compare and change
              </button>
            </li>
          )
        })}
      </ul>

      <fieldset disabled={isBusy} className="border-t border-slate-100 pt-4">
        <legend className="sr-only">What you have already</legend>
        <p className="text-slate-700">Have something already? Then it is not planned and costs nothing here.</p>
        <div className="mt-3 flex flex-wrap gap-2">
          {ownParts.map(([label, isChosen, toggle]) => (
            <button
              key={label}
              type="button"
              aria-pressed={isChosen}
              onClick={toggle}
              className={`${isChosen ? chosenChipClass : chipClass} min-h-11 disabled:opacity-60`}
            >
              {isChosen && <span aria-hidden>✓ </span>}
              {label}
            </button>
          ))}
        </div>
        {isDriving && (
          <p className="mt-3 text-slate-600">
            Press &ldquo;Compare and change&rdquo; above to say when you get there and when you leave.
          </p>
        )}
      </fieldset>

      <div ref={message} aria-live="polite" className="mt-4 empty:hidden">
        {isBusy && !open && <Notice tone="info">Changing your plan. This takes a few seconds.</Notice>}
        {!isBusy && !error && before !== null && (
          <Notice tone="success">
            Your plan is changed. {difference(before, plan.total)}
          </Notice>
        )}
        {!open && <Problem text={error} />}
      </div>

      {open && (
        <CompareDialog
          key={open}
          part={open}
          plan={plan}
          load={actions.load}
          isSaving={isBusy}
          error={error}
          onChoose={save}
          onClose={() => onOpen(null)}
        />
      )}
    </Card>
  )
}

export default PlanChoices
