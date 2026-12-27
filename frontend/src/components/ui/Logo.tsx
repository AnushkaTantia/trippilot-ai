/** A pin whose road leads out and back. */
export function LogoMark({ className }: { className?: string }) {
  return (
    <svg viewBox="0 0 32 32" aria-hidden className={className}>
      <rect width="32" height="32" rx="9" fill="#f7b31d" />
      <path
        d="M16 5.5c-4.4 0-7.75 3.3-7.75 7.6 0 5.4 5.9 9.4 7.75 13.4 1.85-4 7.75-8 7.75-13.4 0-4.3-3.35-7.6-7.75-7.6Z"
        fill="#07373d"
      />
      <circle cx="16" cy="13" r="3" fill="#f7b31d" />
    </svg>
  )
}

export function Logo() {
  return (
    <span className="flex items-center gap-2.5">
      <LogoMark className="size-9" />
      <span className="text-2xl font-bold tracking-tight">TripPilot</span>
    </span>
  )
}
