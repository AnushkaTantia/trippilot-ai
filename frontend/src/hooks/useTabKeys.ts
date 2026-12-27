import { useRef, type KeyboardEvent } from 'react'

/** The arrow keys move between tabs, as screen reader users expect. */
export function useTabKeys<T>(ids: readonly T[], active: T, onChange: (id: T) => void) {
  const list = useRef<HTMLDivElement>(null)

  function onKeyDown(event: KeyboardEvent) {
    const step = { ArrowRight: 1, ArrowLeft: -1 }[event.key]
    if (!step) return
    event.preventDefault()
    const next = (ids.indexOf(active) + step + ids.length) % ids.length
    onChange(ids[next])
    list.current?.querySelectorAll<HTMLElement>('[role=tab]')[next].focus()
  }

  return { list, onKeyDown }
}
