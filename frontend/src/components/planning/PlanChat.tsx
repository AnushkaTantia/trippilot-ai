import { Send } from 'lucide-react'
import { useEffect, useRef, useState, type FormEvent } from 'react'

import type { PlanningMessage } from '../../types/planning'
import { inputClass, primaryButton, Problem } from '../ui/basics'

const EXAMPLES = [
  'A relaxed beach trip from Pune for 2 people, 4 days in February, under ₹40,000',
  'Bhubaneswar to Varanasi by train with my parents, 5 days, not much walking',
]

interface PlanChatProps {
  messages: PlanningMessage[]
  status: string | null
  error: string | null
  onSend: (text: string) => void
}

function PlanChat({ messages, status, error, onSend }: PlanChatProps) {
  const [text, setText] = useState('')
  const end = useRef<HTMLDivElement>(null)

  useEffect(() => {
    end.current?.scrollIntoView({ block: 'nearest' })
  }, [messages, status])

  function submit(event: FormEvent) {
    event.preventDefault()
    if (!text.trim() || status) return
    onSend(text.trim())
    setText('')
  }

  return (
    <div className="flex h-[32rem] flex-col">
      <div className="flex-1 space-y-3 overflow-y-auto pr-1" aria-live="polite">
        {messages.length === 0 && (
          <div className="space-y-3 text-slate-700">
            <p>
              Tell me about the trip you want: where from, when, how many people,
              and your budget. No destination yet? I can suggest one.
            </p>
            {EXAMPLES.map((example) => (
              <button
                key={example}
                type="button"
                onClick={() => setText(example)}
                className="block w-full rounded-xl border border-slate-300 p-3 text-left hover:border-brand-600 hover:bg-brand-50"
              >
                {example}
              </button>
            ))}
          </div>
        )}
        {messages.map((message, index) => (
          <p
            key={index}
            className={`max-w-[88%] whitespace-pre-wrap rounded-2xl px-4 py-2.5 ${
              message.role === 'USER'
                ? 'ml-auto bg-brand-700 text-white'
                : 'bg-slate-100 text-slate-800'
            }`}
          >
            {message.content}
          </p>
        ))}
        {status && (
          <p className="animate-pulse text-slate-600">{status}...</p>
        )}
        <Problem text={error} />
        <div ref={end} />
      </div>

      <form onSubmit={submit} className="mt-3 flex gap-2">
        <input
          aria-label="Message"
          className={inputClass}
          maxLength={2000}
          placeholder="Describe your trip, or what to change"
          value={text}
          onChange={(event) => setText(event.target.value)}
        />
        <button
          type="submit"
          disabled={!text.trim() || status !== null}
          className={primaryButton}
        >
          <Send aria-hidden className="size-5" />
          <span className="sr-only">Send</span>
        </button>
      </form>
    </div>
  )
}

export default PlanChat
