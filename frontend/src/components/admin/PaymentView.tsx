import { useCallback, useState } from 'react'
import { Link, useParams } from 'react-router-dom'

import { useAuth } from '../../context/AuthContext'
import { useLoad } from '../../hooks/useLoad'
import { inWords, PAYMENT_STATES } from '../../lib/admin'
import { dateFromUtc, fromUtc, money, shortDate } from '../../lib/format'
import { cancelPayment, getPayment, payBack } from '../../services/adminService'
import { Card, inputClass, labelClass, Loading, Notice, Page, Problem, textButton } from '../ui/basics'
import { History, List, Row } from './parts'
import StepForm from './StepForm'

function PaymentView() {
  const { paymentId = '' } = useParams()
  const token = useAuth().token ?? ''
  const load = useCallback(() => getPayment(paymentId, token), [paymentId, token])
  const { data, error, reload } = useLoad(load)
  const [done, setDone] = useState<string | null>(null)
  const back = { to: '/admin/find', label: 'Find something else' }

  if (!data) {
    return (
      <Page title="Payment" back={back}>
        {error ? <Problem text={error} onRetry={reload} /> : <Loading cards={3} />}
      </Page>
    )
  }

  const { payment, details } = data
  const facts: [string, string | null][] = [
    ['State', PAYMENT_STATES[payment.status] ?? payment.status],
    ['Paid on', dateFromUtc(payment.createdAt)],
    ['Total', money(payment.total)],
    ['Paid back so far', money(payment.refunded)],
    ['Given back by us', money(details.goodwill)],
    ['Order', details.orderId],
    ['Payment', details.paymentId],
    ['Refund', details.refundId],
    ['What went wrong', details.failureReason],
    ['Next try', details.nextRunAt && `${fromUtc(details.nextRunAt)}, after ${details.attempts} failed`],
  ]

  return (
    <Page title={payment.tripTitle} text={payment.person} back={back}>
      <div className="space-y-5">
        <Notice tone="info">This is a payment of the demo booking. No real money moves here.</Notice>
        {done && <Notice tone="success">{done}</Notice>}
        <Problem text={error} onRetry={reload} />
        <Card title="Payment">
          <dl className="grid gap-x-6 gap-y-3 sm:grid-cols-2">
            {facts
              .filter(([, value]) => value)
              .map(([name, value]) => (
                <div key={name} className="min-w-0">
                  <dt className="text-sm text-slate-600">{name}</dt>
                  <dd className="break-words font-medium text-slate-900">{value}</dd>
                </div>
              ))}
          </dl>
          <p className="mt-4">
            <Link to={`/admin/people/${details.personId}`} className={textButton}>
              See the account
            </Link>
          </p>
          <div className="mt-5 flex flex-wrap gap-3">
            {data.canPayBack > 0 && (
              <StepForm
                label="Give money back"
                explanation={`The bookings stay. At most ${money(data.canPayBack)} is left to give back.`}
                reasonLabel="Why? Only for us"
                onDo={async (step, form) => {
                  setDone(null)
                  await payBack(payment.id, Number(form.get('amount')), step, token)
                  setDone('The money is on its way back. Load the page again in a minute to see it.')
                  reload()
                }}
              >
                <label className={labelClass}>
                  Amount in ₹
                  <input
                    name="amount"
                    type="number"
                    inputMode="decimal"
                    required
                    min={1}
                    max={data.canPayBack}
                    step={0.01}
                    className={`${inputClass} mt-1.5`}
                  />
                </label>
              </StepForm>
            )}
            {data.canCancel && (
              <StepForm
                label="Cancel all without charges"
                explanation="Everything that is still booked is cancelled, and the whole price of it is paid back."
                reasonLabel="Why? Only for us"
                isDanger
                onDo={async (step) => {
                  setDone(null)
                  await cancelPayment(payment.id, step, token)
                  setDone('It is being cancelled. Load the page again in a minute to see it.')
                  reload()
                }}
              />
            )}
          </div>
        </Card>
        <Card title="Bookings">
          <List empty="No bookings.">
            {data.bookings.map((booking) => (
              <Row
                key={booking.id}
                title={booking.title}
                text={[inWords(booking.type), shortDate(booking.startsAt), booking.reference].filter(Boolean).join(', ')}
                side={`${money(booking.price)}, ${inWords(booking.status).toLowerCase()}`}
              />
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

export default PaymentView
