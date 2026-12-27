import { useEffect, type RefObject } from 'react'

/** Closes a menu when the user clicks elsewhere or presses Escape. */
export function useDismiss(
  area: RefObject<HTMLElement | null>,
  isOpen: boolean,
  close: () => void,
) {
  useEffect(() => {
    if (!isOpen) return

    function handlePointer(event: PointerEvent) {
      if (!area.current?.contains(event.target as Node)) close()
    }
    function handleKey(event: KeyboardEvent) {
      if (event.key === 'Escape') close()
    }

    document.addEventListener('pointerdown', handlePointer)
    document.addEventListener('keydown', handleKey)
    return () => {
      document.removeEventListener('pointerdown', handlePointer)
      document.removeEventListener('keydown', handleKey)
    }
  }, [area, isOpen, close])
}
