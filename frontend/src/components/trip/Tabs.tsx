import type { LucideIcon } from 'lucide-react'
import { useRef, type KeyboardEvent } from 'react'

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

/** The arrow keys move between tabs, as screen reader users expect. */
function Tabs<T extends string>({ label, items, active, onChange }: TabsProps<T>) {
  const list = useRef<HTMLDivElement>(null)

  function handleKey(event: KeyboardEvent) {
    const step = { ArrowRight: 1, ArrowLeft: -1 }[event.key]
    if (!step) return
    const index = items.findIndex((item) => item.id === active)
    const next = (index + step + items.length) % items.length
    onChange(items[next].id)
    list.current?.querySelectorAll('button')[next].focus()
  }

  return (
    <div
      ref={list}
      role="tablist"
      aria-label={label}
      onKeyDown={handleKey}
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
          className={`-mb-px flex flex-col items-center gap-1 border-b-3 px-1 py-3 text-sm font-semibold transition sm:flex-row sm:justify-center sm:gap-2 sm:text-base ${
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
