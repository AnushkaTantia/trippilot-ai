import type { ReactNode } from 'react'

export const inputClass =
  'w-full rounded-lg border border-slate-300 bg-white px-3 py-2.5 text-sm text-slate-900 outline-none focus:border-sky-500 focus:ring-2 focus:ring-sky-500/20'

export const primaryButton =
  'rounded-xl bg-slate-900 px-5 py-2.5 text-sm font-semibold text-white transition hover:bg-slate-700 disabled:cursor-not-allowed disabled:opacity-50'

export const secondaryButton =
  'rounded-xl border border-slate-200 bg-white px-4 py-2.5 text-sm font-semibold text-slate-700 transition hover:bg-slate-50 disabled:cursor-not-allowed disabled:opacity-50'

export function Card({ title, children }: { title?: string; children: ReactNode }) {
  return (
    <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm sm:p-6">
      {title && (
        <h2 className="mb-4 text-lg font-semibold text-slate-900">{title}</h2>
      )}
      {children}
    </section>
  )
}

export function Problem({ text }: { text: string | null }) {
  return text ? (
    <p role="alert" className="rounded-xl bg-red-50 p-3 text-sm text-red-700">
      {text}
    </p>
  ) : null
}

export function Hint({ children }: { children: ReactNode }) {
  return <p className="py-6 text-center text-sm text-slate-500">{children}</p>
}
