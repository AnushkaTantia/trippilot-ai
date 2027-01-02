import { ArrowLeft, CircleAlert, CircleCheck, Info, TriangleAlert, type LucideIcon } from 'lucide-react'
import type { ReactNode } from 'react'
import { Link } from 'react-router-dom'

import { usePageTitle } from '../../hooks/usePageTitle'

export const inputClass =
  'w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2.5 text-base text-slate-900 outline-none transition placeholder:text-slate-500 focus:border-brand-600 focus:ring-3 focus:ring-brand-600/20 disabled:bg-slate-100 disabled:text-slate-500'

export const labelClass = 'block text-base font-medium text-slate-800'

const button =
  'inline-flex min-h-11 items-center justify-center gap-2 rounded-xl px-5 py-2 text-base font-semibold transition disabled:cursor-not-allowed disabled:opacity-50'

export const primaryButton = `${button} bg-brand-700 text-white hover:bg-brand-800`

export const secondaryButton = `${button} border border-slate-300 bg-white text-slate-800 hover:border-brand-600 hover:text-brand-700`

/** For the most important button of a page on a dark background. */
export const accentButton = `${button} bg-accent-400 text-brand-950 hover:bg-accent-300`

export const dangerButton = `${button} bg-red-600 text-white hover:bg-red-700`

export const textButton =
  'inline-flex items-center gap-1.5 rounded font-semibold text-brand-700 hover:text-brand-900 hover:underline disabled:opacity-50'

export const chipClass =
  'rounded-full border border-slate-300 bg-white px-4 py-2 text-base text-slate-700 transition hover:border-brand-600 hover:text-brand-700'

export const chosenChipClass =
  'rounded-full border border-brand-700 bg-brand-50 px-4 py-2 text-base font-medium text-brand-800'

interface PageProps {
  title: string
  text?: ReactNode
  back?: { to: string; label: string }
  actions?: ReactNode
  /** Forms are easier to read when they are narrow. */
  isNarrow?: boolean
  children: ReactNode
}

/** The heading and the margins of every page. */
export function Page({ title, text, back, actions, isNarrow, children }: PageProps) {
  usePageTitle(title)

  return (
    <div className={`mx-auto w-full px-4 py-8 sm:px-6 sm:py-10 ${isNarrow ? 'max-w-3xl' : 'max-w-6xl'}`}>
      {back && (
        <Link to={back.to} className={`${textButton} mb-4 text-sm`}>
          <ArrowLeft aria-hidden className="size-4" />
          {back.label}
        </Link>
      )}
      <div className="mb-8 flex flex-wrap items-end justify-between gap-4">
        <div className="min-w-0">
          <h1 className="text-3xl font-bold tracking-tight text-slate-900 sm:text-4xl">{title}</h1>
          {text && <p className="mt-2 max-w-2xl text-lg text-slate-600">{text}</p>}
        </div>
        {actions && <div className="flex flex-wrap gap-3">{actions}</div>}
      </div>
      {children}
    </div>
  )
}

export function Card({ title, children }: { title?: string; children: ReactNode }) {
  return (
    <section className="rounded-2xl border border-slate-200 bg-white p-5 sm:p-6">
      {title && <h2 className="mb-4 text-xl font-semibold text-slate-900">{title}</h2>}
      {children}
    </section>
  )
}

const TONES = {
  success: ['bg-emerald-50 text-emerald-900', CircleCheck],
  info: ['bg-brand-50 text-brand-900', Info],
  warning: ['bg-accent-50 text-amber-950', TriangleAlert],
  error: ['bg-red-50 text-red-800', CircleAlert],
} as const

interface NoticeProps {
  tone: keyof typeof TONES
  children: ReactNode
}

/** A short message inside a page. */
export function Notice({ tone, children }: NoticeProps) {
  const [colors, Icon] = TONES[tone]
  return (
    <div
      role={tone === 'error' ? 'alert' : 'status'}
      className={`flex gap-3 rounded-xl p-4 text-base ${colors}`}
    >
      <Icon aria-hidden className="mt-0.5 size-5 shrink-0" />
      <div className="min-w-0 flex-1">{children}</div>
    </div>
  )
}

interface ProblemProps {
  text: string | null
  onRetry?: () => void
}

/** What went wrong, and a way to try again if there is one. */
export function Problem({ text, onRetry }: ProblemProps) {
  if (!text) return null
  return (
    <Notice tone="error">
      {text}
      {onRetry && (
        <button type="button" onClick={onRetry} className="ml-2 font-semibold underline">
          Try again
        </button>
      )}
    </Notice>
  )
}

export function Hint({ children }: { children: ReactNode }) {
  return <p className="py-6 text-center text-base text-slate-600">{children}</p>
}

interface EmptyStateProps {
  icon: LucideIcon
  title: string
  text: ReactNode
  /** What the user can do about it. */
  children?: ReactNode
}

/** Shown where there is nothing yet, with a next step. */
export function EmptyState({ icon: Icon, title, text, children }: EmptyStateProps) {
  return (
    <section className="rounded-2xl border border-slate-200 bg-white px-6 py-12 text-center">
      <span className="mx-auto flex size-16 items-center justify-center rounded-full bg-brand-50 text-brand-700">
        <Icon aria-hidden className="size-8" strokeWidth={1.75} />
      </span>
      <h2 className="mt-5 text-xl font-semibold text-slate-900">{title}</h2>
      <p className="mx-auto mt-2 max-w-md text-base text-slate-600">{text}</p>
      {children && <div className="mt-6 flex flex-wrap justify-center gap-3">{children}</div>}
    </section>
  )
}

/** Grey boxes in the shape of what is coming. */
export function Loading({ cards = 1, columns = false }: { cards?: number; columns?: boolean }) {
  return (
    <div
      role="status"
      className={columns ? 'grid gap-5 sm:grid-cols-2 lg:grid-cols-3' : 'space-y-5'}
    >
      <span className="sr-only">Loading</span>
      {Array.from({ length: cards }, (_, index) => (
        <div
          key={index}
          aria-hidden
          className="animate-pulse rounded-2xl border border-slate-200 bg-white p-6"
        >
          <div className="h-5 w-1/2 rounded bg-slate-200" />
          <div className="mt-4 h-4 w-full rounded bg-slate-100" />
          <div className="mt-3 h-4 w-4/5 rounded bg-slate-100" />
          <div className="mt-6 h-10 w-32 rounded-xl bg-slate-100" />
        </div>
      ))}
    </div>
  )
}
