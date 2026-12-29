import { useEffect } from 'react'
import { useLocation } from 'react-router-dom'

/** Goes to the part of the page that the address names after "#", and opens it if it is closed. */
export function useHashTarget() {
  const { hash } = useLocation()

  useEffect(() => {
    if (!hash) return
    const target = document.getElementById(decodeURIComponent(hash.slice(1)))
    if (target instanceof HTMLDetailsElement) target.open = true
    target?.scrollIntoView()
  }, [hash])
}
