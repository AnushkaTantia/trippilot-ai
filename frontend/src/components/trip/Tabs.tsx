import type { LucideIcon } from 'lucide-react'

import { useTabKeys } from '../../hooks/useTabKeys'

export interface TabItem<T extends string> {
  id: T
  label: string
  icon: LucideIcon
}

interface TabsProps<T extends string> {
  label: string
  items: readonly TabItem<T>[]
  active: T
  onChange: (id: T) => void
}

function Tabs<T extends string>({ label, items, active, onChange }: TabsProps<T>) {
  const { list, onKeyDown } = useTabKeys(
    items.map(({ id }) => id),
    active,
    onChange,
  )

  return (
    <div
      ref={list}
      role="tablist"
      aria-label={label}
      onKeyDown={onKeyDown}
      className="grid auto-cols-fr grid-flow-col border-b border-slate-300"
    >
      {items.map(({ id, label: name, icon: Icon }) => (
        <button
          key={id}
          id={`tab-${id}`}
          type="button"
          role="tab"
          aria-selected={active === id}
          aria-controls="tab-content"
          tabIndex={active === id ? 0 : -1}
          onClick={() => onChange(id)}
          className={`-mb-px flex flex-col items-center gap-1 border-b-3 px-0.5 py-3 text-xs font-semibold transition min-[400px]:text-sm sm:flex-row sm:justify-center sm:gap-2 sm:text-base ${
            active === id
              ? 'border-brand-700 text-brand-800'
              : 'border-transparent text-slate-600 hover:text-slate-900'
          }`}
        >
          <Icon aria-hidden className="size-5" strokeWidth={1.75} />
          {name}
        </button>
      ))}
    </div>
  )
}

export default Tabs
