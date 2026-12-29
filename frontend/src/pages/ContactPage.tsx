import { CircleCheck } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router-dom'

import EmailNote from '../components/common/EmailNote'
import { OperatorDetails } from '../components/policy/PolicyPage'
import {
  Card,
  chipClass,
  chosenChipClass,
  inputClass,
  labelClass,
  Loading,
  Page,
  primaryButton,
  Problem,
  secondaryButton,
  textButton,
} from '../components/ui/basics'
import { useAuth } from '../context/AuthContext'
import { useAction } from '../hooks/useAction'
import { useStartAtTop } from '../hooks/useStartAtTop'
import { sendMessage, type Topic } from '../services/supportService'

const TOPICS: [Topic, string][] = [
  ['QUESTION', 'A question'],
  ['PROBLEM', 'Something does not work'],
  ['COMPLAINT', 'A complaint'],
  ['MY_DATA', 'My data'],
  ['IDEA', 'An idea'],
]

const HINTS: Record<Topic, string> = {
  QUESTION: 'What would you like to know?',
  PROBLEM: 'What did you do, and what happened then?',
  COMPLAINT: 'What went wrong, and what would make it right for you?',
  MY_DATA: 'What should we do with your data?',
  IDEA: 'What would make TripPilot better for you?',
}

const LONGEST = 2000

function ContactForm({ onSent }: { onSent: (reference: string) => void }) {
  const { user, token } = useAuth()
  const action = useAction()
  const [address] = useSearchParams()
  const [topic, setTopic] = useState<Topic>(
    () => TOPICS.find(([name]) => name === address.get('topic'))?.[0] ?? 'QUESTION',
  )
  const [message, setMessage] = useState('')

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    void action.run(async () => {
      const reference = await sendMessage(
        {
          topic,
          name: String(form.get('name')),
          email: user?.email ?? String(form.get('email')),
          message,
        },
        token ?? undefined,
      )
      onSent(reference)
    })
  }

  return (
    <form onSubmit={submit} className="space-y-6">
      <fieldset>
        <legend className={labelClass}>What is it about?</legend>
        <div className="mt-2 flex flex-wrap gap-2">
          {TOPICS.map(([name, label]) => (
            <button
              key={name}
              type="button"
              aria-pressed={topic === name}
              onClick={() => setTopic(name)}
              className={topic === name ? chosenChipClass : chipClass}
            >
              {label}
            </button>
          ))}
        </div>
      </fieldset>
      {topic === 'MY_DATA' && user && (
        <p className="text-slate-600">
          You can download and delete your data yourself in{' '}
          <Link to="/account" className={textButton}>
            My account
          </Link>
          .
        </p>
      )}
      <label className={labelClass}>
        Your message
        <textarea
          required
          rows={6}
          maxLength={LONGEST}
          placeholder={HINTS[topic]}
          value={message}
          onChange={(event) => setMessage(event.target.value)}
          className={`${inputClass} mt-1.5`}
        />
        {message.length > LONGEST - 300 && (
          <span className="mt-1 block text-sm font-normal text-slate-600">
            {LONGEST - message.length} letters left
          </span>
        )}
      </label>
      <label className={labelClass}>
        Your name
        <input
          name="name"
          autoComplete="name"
          required
          maxLength={100}
          defaultValue={[user?.firstName, user?.lastName].filter(Boolean).join(' ')}
          className={`${inputClass} mt-1.5`}
        />
      </label>
      {user ? (
        <p className="text-slate-600">
          We answer to <strong className="break-words text-slate-900">{user.email}</strong>.
        </p>
      ) : (
        <label className={labelClass}>
          Your email address, for our answer
          <input
            name="email"
            type="email"
            autoComplete="email"
            required
            maxLength={255}
            className={`${inputClass} mt-1.5`}
          />
        </label>
      )}
      <Problem text={action.error} />
      <button type="submit" disabled={action.isBusy} className={`${primaryButton} w-full sm:w-auto`}>
        {action.isBusy ? 'Sending...' : 'Send message'}
      </button>
      <p className="text-slate-600">
        We use this only to answer you.{' '}
        <Link to="/privacy" className={textButton}>
          Privacy policy
        </Link>
      </p>
    </form>
  )
}

function Sent({ reference, onAgain }: { reference: string; onAgain: () => void }) {
  useStartAtTop()
  return (
    <div role="status" className="space-y-4 py-4 text-center">
      <CircleCheck aria-hidden className="mx-auto size-14 text-emerald-700" strokeWidth={1.5} />
      <h2 className="text-2xl font-semibold text-slate-900">Thank you. We got your message.</h2>
      <p className="text-lg text-slate-700">
        Your number is <strong className="whitespace-nowrap text-slate-900">{reference}</strong>. We sent
        it to you by email too.
      </p>
      <div className="text-left">
        <EmailNote />
      </div>
      <button type="button" className={secondaryButton} onClick={onAgain}>
        Write another message
      </button>
    </div>
  )
}

function ContactPage() {
  const { isLoading } = useAuth()
  const [reference, setReference] = useState<string | null>(null)

  return (
    <Page
      title="Contact us"
      text={
        <>
          Many questions have an answer in the{' '}
          <Link to="/help" className={textButton}>
            help centre
          </Link>
          . For everything else, write to us.
        </>
      }
      isNarrow
    >
      <div className="space-y-5">
        <Card>
          {isLoading ? (
            <Loading />
          ) : reference ? (
            <Sent reference={reference} onAgain={() => setReference(null)} />
          ) : (
            <ContactForm onSent={setReference} />
          )}
        </Card>
        <Card title="Complaints">
          <div className="space-y-3 text-slate-700">
            <p>
              You get a number at once, and an answer within one month at the latest. Is it about a ticket, a
              room or a refund? Then the company where you booked can help you faster:{' '}
              <Link to="/cancellations" className={textButton}>
                see how
              </Link>
              .
            </p>
            <OperatorDetails hasFormLink={false} />
          </div>
        </Card>
        <Card title="In an emergency">
          <p className="text-slate-700">
            Call <a href="tel:112" className={textButton}>112</a> for police, fire brigade or ambulance. We
            cannot help in an emergency.
          </p>
        </Card>
      </div>
    </Page>
  )
}

export default ContactPage
