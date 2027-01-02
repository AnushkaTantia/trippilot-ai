import { Inbox } from 'lucide-react'
import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { Link, useLocation } from 'react-router-dom'

import { useAuth } from '../../context/AuthContext'
import { useAction } from '../../hooks/useAction'
import { useLoad } from '../../hooks/useLoad'
import { TOPIC_NAMES } from '../../lib/admin'
import { dateFromUtc } from '../../lib/format'
import { answerMessage, closeMessage, getMessages } from '../../services/adminService'
import type { ReceivedMessage } from '../../types/admin'
import EmailNote from '../common/EmailNote'
import {
  EmptyState,
  inputClass,
  labelClass,
  Loading,
  Notice,
  Page,
  primaryButton,
  Problem,
  secondaryButton,
  textButton,
} from '../ui/basics'

function Message({ message, onDone }: { message: ReceivedMessage; onDone: (text: string) => void }) {
  const token = useAuth().token ?? ''
  const action = useAction()
  const [text, setText] = useState('')

  function answer(event: FormEvent) {
    event.preventDefault()
    void action.run(async () => {
      await answerMessage(message.reference, text, token)
      onDone(`Your answer to ${message.name} is on its way.`)
    })
  }

  function close() {
    void action.run(async () => {
      await closeMessage(message.reference, token)
      onDone(`The message of ${message.name} is done. They got no email.`)
    })
  }

  return (
    <article id={message.reference} className="rounded-2xl border border-slate-200 bg-white p-5 target:border-brand-600 sm:p-6">
      <h3 className="text-lg font-semibold text-slate-900">
        {TOPIC_NAMES[message.topic] ?? message.topic} from {message.name}
      </h3>
      <p className="break-words text-sm text-slate-600">
        {message.reference}, {dateFromUtc(message.createdAt)}, {message.email}
        {!message.closedAt && `. Answer by ${dateFromUtc(message.answerBy)}`}
      </p>
      <p className="mt-3 whitespace-pre-wrap text-slate-900">{message.message}</p>
      {message.userId && (
        <p className="mt-3">
          <Link to={`/admin/people/${message.userId}`} className={textButton}>
            See the account
          </Link>
        </p>
      )}
      {message.closedAt ? (
        <div className="mt-4 rounded-xl bg-slate-50 p-4">
          <p className="text-sm text-slate-600">
            {message.answer ? 'Our answer' : 'Done without an answer'}, {dateFromUtc(message.closedAt)}
          </p>
          {message.answer && <p className="mt-1 whitespace-pre-wrap text-slate-900">{message.answer}</p>}
        </div>
      ) : (
        <form onSubmit={answer} className="mt-4 space-y-3">
          <label className={labelClass}>
            Your answer, sent by email
            <textarea
              required
              maxLength={2000}
              rows={4}
              value={text}
              onChange={(event) => setText(event.target.value)}
              className={`${inputClass} mt-1.5`}
            />
          </label>
          <Problem text={action.error} />
          <div className="flex flex-wrap gap-3">
            <button type="submit" disabled={action.isBusy} className={primaryButton}>
              Send the answer
            </button>
            <button type="button" disabled={action.isBusy} className={secondaryButton} onClick={close}>
              Done without an answer
            </button>
          </div>
        </form>
      )}
    </article>
  )
}

function MessagesView() {
  const token = useAuth().token ?? ''
  const { hash } = useLocation()
  const load = useCallback(() => getMessages(token), [token])
  const { data, error, reload } = useLoad(load)
  const [done, setDone] = useState<string | null>(null)
  const isLoaded = data !== null

  // The messages were not there yet when the browser looked for the one in the address.
  useEffect(() => {
    if (isLoaded && hash) document.getElementById(hash.slice(1))?.scrollIntoView()
  }, [isLoaded, hash])

  const open = data?.filter((message) => !message.closedAt) ?? []
  const closed = data?.filter((message) => message.closedAt) ?? []
  const onDone = (text: string) => {
    setDone(text)
    reload()
  }

  return (
    <Page title="Messages" text="The oldest first. The law gives us one month for a complaint." isNarrow>
      <div className="space-y-5">
        {done && <Notice tone="success">{done}</Notice>}
        <EmailNote />
        <Problem text={error} onRetry={reload} />
        {!data && !error && <Loading cards={2} />}
        {data && open.length === 0 && (
          <EmptyState icon={Inbox} title="Nobody waits for an answer" text="New messages appear here." />
        )}
        {open.length > 0 && <h2 className="text-xl font-semibold text-slate-900">Waiting for us ({open.length})</h2>}
        {open.map((message) => (
          <Message key={message.reference} message={message} onDone={onDone} />
        ))}
        {closed.length > 0 && <h2 className="pt-4 text-xl font-semibold text-slate-900">Done</h2>}
        {closed.map((message) => (
          <Message key={message.reference} message={message} onDone={onDone} />
        ))}
      </div>
    </Page>
  )
}

export default MessagesView
