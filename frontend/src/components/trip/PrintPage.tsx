import { ArrowLeft, Printer } from 'lucide-react'
import type { ReactNode } from 'react'
import { Link } from 'react-router-dom'

import { usePageTitle } from '../../hooks/usePageTitle'
import { primaryButton, textButton } from '../ui/basics'

interface PrintPageProps {
  /** Also the name of the file when somebody saves it as PDF */
  title: string
  back: { to: string; label: string }
  children: ReactNode
}

/** A sheet of paper on the screen. When it is printed, everything around it disappears. */
function PrintPage({ title, back, children }: PrintPageProps) {
  usePageTitle(title)

  return (
    <div className="mx-auto max-w-4xl px-4 py-8 sm:px-6 print:max-w-none print:p-0">
      <div className="mb-6 flex flex-wrap items-end justify-between gap-4 print:hidden">
        <div>
          <Link to={back.to} className={`${textButton} text-sm`}>
            <ArrowLeft aria-hidden className="size-4" />
            {back.label}
          </Link>
          <p className="mt-2 max-w-xl text-slate-600">
            To keep it as a PDF, press the button and choose “Save as PDF” instead of a printer.
          </p>
        </div>
        <button type="button" className={primaryButton} onClick={() => window.print()}>
          <Printer aria-hidden className="size-5" />
          Print or save as PDF
        </button>
      </div>
      <article className="space-y-7 rounded-2xl border border-slate-200 bg-white p-5 sm:p-10 print:rounded-none print:border-0 print:p-0">
        {children}
      </article>
    </div>
  )
}

export default PrintPage
