import { useCallback, useState } from 'react'
import { useParams } from 'react-router-dom'

import { useAuth } from '../../context/AuthContext'
import { useLoad } from '../../hooks/useLoad'
import { inWords } from '../../lib/admin'
import { dateFromUtc, dateRange, fromUtc, people } from '../../lib/format'
import { changePerson, getPerson, type Step } from '../../services/adminService'
import { Card, Loading, Notice, Page, Problem } from '../ui/basics'
import { History, List, MessageRow, PaymentRow, Row, State } from './parts'
import StepForm from './StepForm'

const ROLES = { OWNER: 'Owner', EDITOR: 'Can change it', VIEWER: 'Can look' }
const DONE = {
  block: 'The account is blocked. They got an email with the reason.',
  unblock: 'The account is open again. They got an email.',
  'sign-out': 'All devices are signed out.',
}

function PersonView() {
  const { personId = '' } = useParams()
  const token = useAuth().token ?? ''
  const load = useCallback(() => getPerson(personId, token), [personId, token])
  const { data, error, reload } = useLoad(load)
  const [done, setDone] = useState<keyof typeof DONE | null>(null)
  const back = { to: '/admin/find', label: 'Find somebody else' }

  if (!data) {
    return (
      <Page title="Account" back={back}>
        {error ? <Problem text={error} onRetry={reload} /> : <Loading cards={3} />}
      </Page>
    )
  }

  const { account } = data
  const isBlocked = account.status === 'BLOCKED'
  const change = (kind: keyof typeof DONE) => async (step: Step) => {
    setDone(null)
    await changePerson(account.id, kind, step, token)
    setDone(kind)
    reload()
  }

  return (
    <Page title={account.name || 'No name'} text={account.email} back={back}>
      <div className="space-y-5">
        {done && <Notice tone="success">{DONE[done]}</Notice>}
        <Problem text={error} onRetry={reload} />
        <Card title="Account">
          <p>
            <State state={isBlocked ? 'PROBLEM' : 'OK'}>{isBlocked ? 'Blocked' : 'Open'}</State>
          </p>
          <p className="mt-2 text-slate-700">
            Since {dateFromUtc(account.joinedAt)}. Signed in on {account.devices}{' '}
            {account.devices === 1 ? 'device' : 'devices'}
            {account.lastSeenAt && `, last seen ${fromUtc(account.lastSeenAt)}`}.
          </p>
          {data.isAdmin && <p className="mt-2 text-slate-700">This person is an admin and cannot be blocked.</p>}
          <div className="mt-5 flex flex-wrap gap-3">
            {account.devices > 0 && (
              <StepForm
                label="Sign out all devices"
                explanation="For a lost phone, or when somebody else got in. They can sign in again with their password."
                reasonLabel="Why? Only for us"
                onDo={change('sign-out')}
              />
            )}
            {isBlocked ? (
              <StepForm
                label="Open the account again"
                explanation="They can sign in again at once and get an email about it."
                reasonLabel="Why? Only for us"
                onDo={change('unblock')}
              />
            ) : (
              !data.isAdmin && (
                <StepForm
                  label="Block this account"
                  explanation="They are signed out everywhere and cannot sign in. Nothing is deleted."
                  reasonLabel="Why? We send this to them by email"
                  isDanger
                  onDo={change('block')}
                />
              )
            )}
          </div>
        </Card>
        <Card title="Trips">
          <List empty="No trips.">
            {data.trips.map((trip) => (
              <Row
                key={trip.id}
                title={trip.title}
                text={`${dateRange(trip.startDate, trip.endDate)}, ${people(trip.people)} in the group, ${trip.ownBookings} booked`}
                side={`${ROLES[trip.role]}, ${inWords(trip.status).toLowerCase()}`}
              />
            ))}
          </List>
        </Card>
        <Card title="Messages to us">
          <List empty="No messages.">
            {data.messages.map((message) => (
              <MessageRow key={message.reference} message={message} />
            ))}
          </List>
        </Card>
        <Card title="Payments">
          <List empty="No payments. People pay on the websites where they book.">
            {data.payments.map((payment) => (
              <PaymentRow key={payment.id} payment={payment} />
            ))}
          </List>
        </Card>
        <Card title="What our team did">
          <History actions={data.history} />
        </Card>
      </div>
    </Page>
  )
}

export default PersonView
