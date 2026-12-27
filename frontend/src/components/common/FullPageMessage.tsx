import type { LucideIcon } from 'lucide-react'
import type { ReactNode } from 'react'

import { usePageTitle } from '../../hooks/usePageTitle'

interface FullPageMessageProps {
  icon: LucideIcon
  title: string
  text: string
  children: ReactNode
}

/** Takes the place of a page that cannot be shown. */
function FullPageMessage({ icon: Icon, title, text, children }: FullPageMessageProps) {
  usePageTitle(title)

  return (
    <div className="mx-auto flex max-w-xl flex-col items-center px-6 py-20 text-center sm:py-28">
      <span className="flex size-20 items-center justify-center rounded-full bg-accent-100 text-accent-700">
        <Icon aria-hidden className="size-10" strokeWidth={1.75} />
      </span>
      <h1 className="mt-6 text-3xl font-bold tracking-tight text-slate-900">{title}</h1>
      <p className="mt-3 text-lg text-slate-600">{text}</p>
      <div className="mt-8 flex flex-wrap justify-center gap-3">{children}</div>
    </div>
  )
}

export default FullPageMessage
