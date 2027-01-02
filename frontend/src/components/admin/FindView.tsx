import { Search } from 'lucide-react'
import { useState, type FormEvent } from 'react'

import { useAuth } from '../../context/AuthContext'
import { useAction } from '../../hooks/useAction'
import { dateFromUtc } from '../../lib/format'
import { find } from '../../services/adminService'
import type { Found } from '../../types/admin'
import { Card, Hint, inputClass, labelClass, Page, primaryButton, Problem } from '../ui/basics'
import { MessageRow, PaymentRow, Row } from './parts'

function FindView() {
  const token = useAuth().token ?? ''
  const action = useAction()
  const [text, setText] = useState('')
  const [found, setFound] = useState<Found | null>(null)

  function submit(event: FormEvent) {
    event.preventDefault()
    void action.run(async () => setFound(await find(text, token)))
  }

  const isEmpty = found && found.people.length + found.payments.length + found.messages.length === 0

  return (
    <Page title="Find somebody" text="Every page of a person that you open is written down, and they can see it.">
      <form onSubmit={submit} className="space-y-4">
        <label htmlFor="find" className={labelClass}>
          Name, email address, PNR, or the number of a payment or message
        </label>
        <div className="flex flex-wrap gap-3">
          <input
            id="find"
            type="search"
            required
            minLength={3}
            maxLength={200}
            autoComplete="off"
            value={text}
            onChange={(event) => setText(event.target.value)}
            className={`${inputClass} min-w-0 flex-1 basis-56`}
          />
          <button type="submit" disabled={action.isBusy} className={primaryButton}>
            <Search aria-hidden className="size-5" />
            Find
          </button>
        </div>
        <Problem text={action.error} />
      </form>

      <div aria-live="polite" className="mt-6 space-y-5">
        {isEmpty && <Hint>Nobody and nothing found. Try a part of the name or address.</Hint>}
        {found && found.people.length > 0 && (
          <Card title="People">
            <ul className="divide-y divide-slate-100">
              {found.people.map((person) => (
                <Row
                  key={person.id}
                  to={`/admin/people/${person.id}`}
                  title={person.name || person.email}
                  text={person.email}
                  side={person.status === 'BLOCKED' ? 'Blocked' : `Since ${dateFromUtc(person.joinedAt)}`}
                />
              ))}
            </ul>
          </Card>
        )}
        {found && found.payments.length > 0 && (
          <Card title="Payments">
            <ul className="divide-y divide-slate-100">
              {found.payments.map((payment) => (
                <PaymentRow key={payment.id} payment={payment} withPerson />
              ))}
            </ul>
          </Card>
        )}
        {found && found.messages.length > 0 && (
          <Card title="Messages">
            <ul className="divide-y divide-slate-100">
              {found.messages.map((message) => (
                <MessageRow key={message.reference} message={message} />
              ))}
            </ul>
          </Card>
        )}
      </div>
    </Page>
  )
}

export default FindView
