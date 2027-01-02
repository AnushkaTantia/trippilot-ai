import type { ReactNode } from 'react'
import { Link } from 'react-router-dom'

import { useHashTarget } from '../../hooks/useHashTarget'
import { useLoad } from '../../hooks/useLoad'
import { getOperator } from '../../services/supportService'
import { Page, textButton } from '../ui/basics'

interface Section {
  id: string
  title: string
  body: ReactNode
}

interface PolicyPageProps {
  title: string
  text: string
  /** Like "29 December 2026" */
  changedOn: string
  /** What everybody should know, in a few lines */
  short: ReactNode
  sections: Section[]
}

/** Long texts in small parts, with the most important things first. */
export function PolicyPage({ title, text, changedOn, short, sections }: PolicyPageProps) {
  useHashTarget()

  return (
    <Page title={title} text={text}>
      <div className="grid grid-cols-1 gap-10 lg:grid-cols-[15rem_minmax(0,1fr)]">
        <nav aria-label="On this page" className="lg:sticky lg:top-24 lg:self-start">
          <p className="mb-3 font-semibold text-slate-900">On this page</p>
          <ul className="space-y-2">
            {sections.map(({ id, title: name }) => (
              <li key={id}>
                <a href={`#${id}`} className="text-brand-700 hover:underline">
                  {name}
                </a>
              </li>
            ))}
          </ul>
        </nav>
        <article className="max-w-2xl space-y-10 text-lg leading-relaxed text-slate-700 [&_li]:mt-2 [&_strong]:text-slate-900 [&_ul]:list-disc [&_ul]:pl-6">
          <div className="space-y-3 rounded-2xl bg-brand-50 p-5 text-slate-800 sm:p-6">
            <h2 className="text-xl font-semibold text-slate-900">In short</h2>
            {short}
          </div>
          {sections.map(({ id, title: name, body }) => (
            <section key={id} id={id} className="scroll-mt-24 space-y-3">
              <h2 className="text-2xl font-semibold text-slate-900">{name}</h2>
              {body}
            </section>
          ))}
          <p className="border-t border-slate-200 pt-5 text-base text-slate-600">
            Last changed on {changedOn}.
          </p>
        </article>
      </div>
    </Page>
  )
}

/** Names the operator, and how to reach them. The page with the form needs no link to it. */
export function OperatorDetails({ hasFormLink = true }: { hasFormLink?: boolean }) {
  const { data } = useLoad(getOperator)
  const isNamed = data !== null && data.name !== 'TripPilot'
  if (!hasFormLink && !isNamed && !data?.email) return null

  return (
    <p>
      {isNamed && (
        <>
          TripPilot is run by <strong>{data.name}</strong>.{' '}
        </>
      )}
      {data?.email && (
        <>
          Write to{' '}
          <a href={`mailto:${data.email}`} className={`${textButton} wrap-anywhere`}>
            {data.email}
          </a>
          {hasFormLink ? ', or use the ' : '.'}
        </>
      )}
      {hasFormLink && (
        <>
          {!data?.email && 'Use the '}
          <Link to="/contact" className={textButton}>
            contact form
          </Link>
          .
        </>
      )}
    </p>
  )
}
