import { ChevronDown, MessageCircle, Search } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router-dom'

import { inputClass, Page, primaryButton, textButton } from '../components/ui/basics'
import { useHashTarget } from '../hooks/useHashTarget'
import { HELP, searchHelp, type Answer } from '../lib/help'

function Question({ answer }: { answer: Answer }) {
  return (
    <details
      id={answer.id}
      className="group scroll-mt-24 rounded-2xl border border-slate-200 bg-white open:border-brand-300"
    >
      <summary className="flex min-h-14 cursor-pointer list-none items-center justify-between gap-4 rounded-2xl px-5 py-3.5 text-lg font-medium text-slate-900 hover:text-brand-700 [&::-webkit-details-marker]:hidden">
        {answer.question}
        <ChevronDown
          aria-hidden
          className="size-5 shrink-0 text-slate-500 transition group-open:rotate-180"
        />
      </summary>
      <div className="space-y-3 px-5 pb-5 text-lg text-slate-700">
        {answer.text.map((text) => (
          <p key={text}>{text}</p>
        ))}
        {answer.link && (
          <Link to={answer.link.to} className={textButton}>
            {answer.link.label}
          </Link>
        )}
      </div>
    </details>
  )
}

function HelpPage() {
  useHashTarget()
  const [typed, setTyped] = useState('')
  const isSearching = typed.trim().length > 1
  const found = isSearching ? searchHelp(typed) : []

  return (
    <Page title="How can we help?" text="Answers to what people ask most." isNarrow>
      <div className="relative">
        <Search
          aria-hidden
          className="pointer-events-none absolute left-4 top-1/2 size-5 -translate-y-1/2 text-slate-500"
        />
        <input
          type="search"
          aria-label="Search the help"
          placeholder="For example: refund, code, invite"
          value={typed}
          onChange={(event) => setTyped(event.target.value)}
          className={`${inputClass} min-h-14 pl-12 text-lg`}
        />
      </div>

      {isSearching ? (
        <section className="mt-8" aria-live="polite">
          <h2 className="mb-4 text-xl font-semibold text-slate-900">
            {found.length === 0
              ? 'We found nothing for these words'
              : found.length === 1
                ? '1 answer'
                : `${found.length} answers`}
          </h2>
          {found.length === 0 ? (
            <p className="text-lg text-slate-600">Try one simple word, or write to us.</p>
          ) : (
            <div className="space-y-3">
              {found.map((answer) => (
                <Question key={answer.id} answer={answer} />
              ))}
            </div>
          )}
        </section>
      ) : (
        HELP.map((group) => (
          <section key={group.title} className="mt-8">
            <h2 className="mb-4 text-xl font-semibold text-slate-900">{group.title}</h2>
            <div className="space-y-3">
              {group.answers.map((answer) => (
                <Question key={answer.id} answer={answer} />
              ))}
            </div>
          </section>
        ))
      )}

      <section className="mt-10 rounded-2xl bg-brand-50 p-6 text-center">
        <h2 className="text-xl font-semibold text-slate-900">Nothing that helps?</h2>
        <p className="mb-5 mt-1 text-lg text-slate-700">Write to us. A person reads it.</p>
        <Link to="/contact" className={primaryButton}>
          <MessageCircle aria-hidden className="size-5" />
          Contact us
        </Link>
      </section>
    </Page>
  )
}

export default HelpPage
