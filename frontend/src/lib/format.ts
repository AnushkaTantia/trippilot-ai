const rupees = new Intl.NumberFormat('en-IN', {
  style: 'currency',
  currency: 'INR',
  maximumFractionDigits: 0,
})

export function money(amount: number): string {
  return rupees.format(amount)
}

/** Takes "2027-02-10" or "2027-02-10T09:30:00" without shifting the time zone. */
export function shortDate(value: string): string {
  const [year, month, day] = value.slice(0, 10).split('-').map(Number)
  return new Intl.DateTimeFormat('en-IN', {
    weekday: 'short',
    day: 'numeric',
    month: 'short',
  }).format(new Date(year, month - 1, day))
}

/** Takes "09:30:00" or "2027-02-10T09:30:00". */
export function time(value: string): string {
  return (value.includes('T') ? value.split('T')[1] : value).slice(0, 5)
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

export function errorText(error: unknown): string {
  return error instanceof Error ? error.message : 'Something went wrong.'
}
