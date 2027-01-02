export function money(amount: number, currency: string | null = 'INR'): string {
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: currency ?? 'INR',
    maximumFractionDigits: 0,
  }).format(amount)
}

/** Takes "2027-02-10" or "2027-02-10T09:30:00" without shifting the time zone. */
export function shortDate(value: string): string {
  return new Intl.DateTimeFormat('en-IN', {
    weekday: 'short',
    day: 'numeric',
    month: 'short',
  }).format(localDate(value))
}

const range = new Intl.DateTimeFormat('en-IN', {
  day: 'numeric',
  month: 'short',
  year: 'numeric',
})

function localDate(value: string): Date {
  const [year, month, day] = value.slice(0, 10).split('-').map(Number)
  return new Date(year, month - 1, day)
}

/** "10 – 14 Feb 2027" */
export function dateRange(start: string, end: string): string {
  return range.formatRange(localDate(start), localDate(end))
}

export function people(count: number): string {
  return count === 1 ? '1 person' : `${count} people`
}

/** Takes "09:30:00" or "2027-02-10T09:30:00". */
export function time(value: string): string {
  return (value.includes('T') ? value.split('T')[1] : value).slice(0, 5)
}

/** "2 h 55 min" */
export function duration(minutes: number): string {
  const hours = Math.floor(minutes / 60)
  const rest = minutes % 60
  return [hours > 0 && `${hours} h`, (rest > 0 || hours === 0) && `${rest} min`]
    .filter(Boolean)
    .join(' ')
}

/** For times that the server sends in UTC without a zone. */
export function fromUtc(value: string): string {
  return new Date(`${value}Z`).toLocaleString('en-IN', {
    day: 'numeric',
    month: 'short',
    hour: '2-digit',
    minute: '2-digit',
  })
}

/** Also with the year, for lists that go back a long time. */
export function dateFromUtc(value: string): string {
  return range.format(new Date(`${value}Z`))
}

export function errorText(error: unknown): string {
  return error instanceof Error ? error.message : 'Something went wrong.'
}
