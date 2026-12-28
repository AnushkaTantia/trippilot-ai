import { useState, type ReactNode } from 'react'

import { chipClass, chosenChipClass, inputClass, secondaryButton } from '../ui/basics'

interface OptionControlsProps<F extends string, S extends string> {
  filters: [value: F, label: string][]
  filter: F
  onFilter: (value: F) => void
  sorts: Record<S, string>
  sort: S
  onSort: (value: S) => void
  /** One more choice */
  children?: ReactNode
}

/** Filters and the order of a list. The same for hotels and journeys. */
export function OptionControls<F extends string, S extends string>({
  filters,
  filter,
  onFilter,
  sorts,
  sort,
  onSort,
  children,
}: OptionControlsProps<F, S>) {
  return (
    <div className="space-y-3">
      {/* One kind needs no filter: "All" and that kind are the same. */}
      {filters.length > 2 && (
        <div role="group" aria-label="Show only" className="flex flex-wrap gap-2">
          {filters.map(([value, label]) => (
            <button
              key={value}
              type="button"
              aria-pressed={filter === value}
              onClick={() => onFilter(value)}
              className={`${filter === value ? chosenChipClass : chipClass} min-h-11`}
            >
              {label}
            </button>
          ))}
        </div>
      )}
      <div className="flex flex-wrap items-center gap-x-6 gap-y-3">
        {children}
        <label className="flex items-center gap-2 whitespace-nowrap text-slate-700">
          Sort by
          <select
            value={sort}
            onChange={(event) => onSort(event.target.value as S)}
            className={`${inputClass} w-auto`}
          >
            {Object.entries<string>(sorts).map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </select>
        </label>
      </div>
    </div>
  )
}

/** People read a few options well, but not thirty. */
const FIRST = 8

/** The first options, and a button for the others. Give it a new key when the order changes. */
export function OptionList({ children }: { children: ReactNode[] }) {
  const [isAll, setIsAll] = useState(false)
  const hidden = children.length - FIRST
  return (
    <>
      <ul className="space-y-4">{isAll ? children : children.slice(0, FIRST)}</ul>
      {!isAll && hidden > 0 && (
        <button type="button" onClick={() => setIsAll(true)} className={`${secondaryButton} w-full`}>
          Show {hidden} more
        </button>
      )}
    </>
  )
}

/** For example "Cheapest" */
export function Mark({ children }: { children: ReactNode }) {
  return (
    <span className="rounded-full bg-emerald-50 px-3 py-0.5 text-sm font-semibold text-emerald-800">
      {children}
    </span>
  )
}
