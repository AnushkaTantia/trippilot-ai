import { useEffect } from 'react'

import { useTabKeys } from '../../hooks/useTabKeys'
import { shortDate } from '../../lib/format'
import type { TripDay } from '../../lib/tripDays'

/** The tab that shows all days at a glance */
export const WHOLE_TRIP = 0

interface DayTabsProps {
  id: string
  days: TripDay[]
  selected: number
  onSelect: (day: number) => void
}

function DayTabs({ id, days, selected, onSelect }: DayTabsProps) {
  const { list, onKeyDown } = useTabKeys(
    [WHOLE_TRIP, ...days.map(({ number }) => number)],
    selected,
    onSelect,
  )

  // Moves only the row of tabs. scrollIntoView would move the page too.
  useEffect(() => {
    const row = list.current
    const tab = row?.querySelector<HTMLElement>('[aria-selected=true]')
    if (row && tab) {
      row.scrollTo({ left: tab.offsetLeft - (row.clientWidth - tab.offsetWidth) / 2 })
    }
  }, [list, selected])

  const tabs = [
    { number: WHOLE_TRIP, name: 'Whole trip', detail: `${days.length} days` },
    ...days.map(({ number, date }) => ({
      number,
      name: `Day ${number}`,
      detail: shortDate(date),
    })),
  ]

  return (
    <div
      ref={list}
      role="tablist"
      aria-label="Days"
      onKeyDown={onKeyDown}
      className="relative flex gap-2 overflow-x-auto px-1 py-2 [scrollbar-width:thin]"
    >
      {tabs.map(({ number, name, detail }) => (
        <button
          key={number}
          id={`${id}-tab-${number}`}
          type="button"
          role="tab"
          aria-selected={selected === number}
          aria-controls={`${id}-day`}
          tabIndex={selected === number ? 0 : -1}
          onClick={() => onSelect(number)}
          className={`shrink-0 rounded-xl border px-4 py-1.5 text-left transition ${
            selected === number
              ? 'border-brand-700 bg-brand-700 text-white'
              : 'border-slate-300 bg-white text-slate-800 hover:border-brand-600'
          }`}
        >
          <span className="block font-semibold">{name}</span>
          <span
            className={`block text-sm ${selected === number ? 'text-brand-100' : 'text-slate-600'}`}
          >
            {detail}
          </span>
        </button>
      ))}
    </div>
  )
}

export default DayTabs
