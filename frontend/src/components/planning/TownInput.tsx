import { useEffect, useId, useState, type KeyboardEvent } from 'react'

import { useAuth } from '../../context/AuthContext'
import { suggestTowns } from '../../services/destinationService'
import type { TownSuggestion } from '../../types/destination'
import { inputClass, labelClass } from '../ui/basics'

interface TownInputProps {
  label: string
  placeholder: string
  value: string
  onChange: (value: string) => void
}

const WAIT_FOR_TYPING_MS = 350

/** A text box that offers towns while you type. Anything can be typed; the list only helps. */
function TownInput({ label, placeholder, value, onChange }: TownInputProps) {
  const token = useAuth().token ?? ''
  const id = useId()
  const [towns, setTowns] = useState<TownSuggestion[]>([])
  const [isOpen, setIsOpen] = useState(false)
  const [active, setActive] = useState(-1)

  useEffect(() => {
    const text = value.trim()
    if (!isOpen || text.length < 2) return
    let cancelled = false
    const timer = setTimeout(() => {
      suggestTowns(text, token).then(
        (found) => {
          if (cancelled) return
          setTowns(found)
          setActive(-1)
        },
        () => {
          // Without suggestions the box still works.
          if (!cancelled) setTowns([])
        },
      )
    }, WAIT_FOR_TYPING_MS)
    return () => {
      cancelled = true
      clearTimeout(timer)
    }
  }, [value, isOpen, token])

  const shown = isOpen && value.trim().length >= 2 ? towns : []

  function choose(town: TownSuggestion) {
    onChange(town.fullName)
    setIsOpen(false)
    setTowns([])
  }

  function handleKey(event: KeyboardEvent) {
    if (event.key === 'Escape') setIsOpen(false)
    if (shown.length === 0) return
    if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
      event.preventDefault()
      const step = event.key === 'ArrowDown' ? 1 : -1
      setActive((old) => (old + step + shown.length) % shown.length)
    }
    if (event.key === 'Enter' && active >= 0) {
      event.preventDefault()
      choose(shown[active])
    }
  }

  return (
    <div className="relative">
      <label htmlFor={id} className={labelClass}>
        {label}
      </label>
      <input
        id={id}
        role="combobox"
        aria-expanded={shown.length > 0}
        aria-controls={`${id}-list`}
        aria-autocomplete="list"
        aria-activedescendant={active >= 0 ? `${id}-${active}` : undefined}
        autoComplete="off"
        required
        maxLength={150}
        placeholder={placeholder}
        value={value}
        onChange={(event) => {
          onChange(event.target.value)
          setIsOpen(true)
        }}
        onKeyDown={handleKey}
        onBlur={() => setIsOpen(false)}
        className={`${inputClass} mt-1.5`}
      />
      <p role="status" className="sr-only">
        {shown.length > 0 && (shown.length === 1 ? '1 town found' : `${shown.length} towns found, use the arrow keys`)}
      </p>
      {shown.length > 0 && (
        <ul
          id={`${id}-list`}
          role="listbox"
          aria-label={label}
          className="absolute z-20 mt-1 w-full overflow-hidden rounded-xl border border-slate-200 bg-white shadow-xl"
        >
          {shown.map((town, index) => (
            <li
              key={town.fullName}
              id={`${id}-${index}`}
              role="option"
              aria-selected={index === active}
              // Before the text box loses focus, which would close the list.
              onMouseDown={(event) => {
                event.preventDefault()
                choose(town)
              }}
              className={`cursor-pointer px-3 py-3 text-base text-slate-800 ${
                index === active ? 'bg-brand-50' : 'hover:bg-slate-50'
              }`}
            >
              {town.fullName}
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}

export default TownInput
