import { ChevronRight, CircleCheck, CircleMinus, TriangleAlert, type LucideIcon } from 'lucide-react'
import type { ReactNode } from 'react'
import { Link } from 'react-router-dom'

import { ACTION_NAMES, PAYMENT_STATES, TOPIC_NAMES } from '../../lib/admin'
import { dateFromUtc, fromUtc, money } from '../../lib/format'
import type { AdminAction, Alarm, FoundMessage, FoundPayment } from '../../types/admin'
import { Hint } from '../ui/basics'

const STATES: Record<'OK' | 'PROBLEM' | 'OFF', [LucideIcon, string, string]> = {
  OK: [CircleCheck, 'text-emerald-700', 'Works'],
  PROBLEM: [TriangleAlert, 'text-red-700', 'Problem'],
  OFF: [CircleMinus, 'text-slate-500', 'Off'],
}

/** A state with a sign and a word, because not everybody can tell the colours apart. */
export function State({ state, children }: { state: keyof typeof STATES; children?: ReactNode }) {
  const [Icon, color, word] = STATES[state]
  return (
    <span className="inline-flex items-center gap-1.5 font-medium text-slate-800">
      <Icon aria-hidden className={`size-5 shrink-0 ${color}`} />
      {children ?? word}
    </span>
  )
}

interface RowProps {
  to?: string
  title: ReactNode
  text: ReactNode
  /** On the right */
  side?: ReactNode
}

export function Row({ to, title, text, side }: RowProps) {
  const content = (
    <>
      <span className="min-w-0 flex-1 basis-48">
        <span className="block break-words font-medium text-slate-900">{title}</span>
        <span className="block break-words text-sm text-slate-600">{text}</span>
      </span>
      {side && <span className="text-sm text-slate-700">{side}</span>}
      {to && <ChevronRight aria-hidden className="size-5 shrink-0 text-slate-500" />}
    </>
  )
  const look = 'flex min-h-14 flex-wrap items-center gap-x-4 gap-y-1 py-3'
  return (
    <li>
      {to ? (
        <Link to={to} className={`${look} -mx-2 rounded-lg px-2 hover:bg-slate-50`}>
          {content}
        </Link>
      ) : (
        <div className={look}>{content}</div>
      )}
    </li>
  )
}

export function List({ empty, children }: { empty: string; children: ReactNode[] }) {
  return children.length === 0 ? <Hint>{empty}</Hint> : <ul className="divide-y divide-slate-100">{children}</ul>
}

export function PaymentRow({ payment, withPerson }: { payment: FoundPayment; withPerson?: boolean }) {
  return (
    <Row
      to={`/admin/payments/${payment.id}`}
      title={payment.tripTitle}
      text={`${withPerson ? `${payment.person}, ` : ''}${dateFromUtc(payment.createdAt)}`}
      side={`${money(payment.total)}, ${(PAYMENT_STATES[payment.status] ?? payment.status).toLowerCase()}`}
    />
  )
}

export function MessageRow({ message }: { message: FoundMessage }) {
  return (
    <Row
      to={`/admin/messages#${message.reference}`}
      title={`${TOPIC_NAMES[message.topic] ?? message.topic} from ${message.name}`}
      text={`${message.reference}, ${dateFromUtc(message.createdAt)}`}
      side={message.closedAt ? 'Done' : 'Open'}
    />
  )
}

/** Who of our team did what */
export function History({ actions }: { actions: AdminAction[] }) {
  return (
    <List empty="Nothing yet.">
      {actions.map((action, index) => (
        <Row
          key={index}
          title={`${ACTION_NAMES[action.action]}${action.amount === null ? '' : `: ${money(action.amount)}`}`}
          text={[action.reason, action.admin ?? 'A deleted account'].filter(Boolean).join(' · ')}
          side={fromUtc(action.createdAt)}
        />
      ))}
    </List>
  )
}

/** What is wrong right now, and what was wrong in the last days */
export function Alarms({ alarms }: { alarms: Alarm[] }) {
  const now = alarms.filter((alarm) => alarm.endedAt === null)
  const over = alarms.filter((alarm) => alarm.endedAt !== null)
  return (
    <div className="space-y-4">
      {now.length === 0 && (
        <p className="text-lg">
          <State state="OK">Everything works.</State>
        </p>
      )}
      {now.map((alarm) => (
        <div key={alarm.name} className="rounded-xl border border-red-200 bg-red-50 p-4">
          <h3 className="flex items-start gap-2 font-semibold text-red-900">
            <TriangleAlert aria-hidden className="mt-0.5 size-5 shrink-0" />
            {alarm.title}
          </h3>
          <p className="mt-1 text-slate-800">{alarm.text}</p>
          <p className="mt-1 text-sm text-slate-700">Since {fromUtc(alarm.startedAt)}</p>
        </div>
      ))}
      {over.length > 0 && (
        <details>
          <summary className="py-2 font-medium text-slate-800">Over now ({over.length})</summary>
          <ul className="divide-y divide-slate-100">
            {over.map((alarm) => (
              <Row
                key={alarm.name}
                title={alarm.title}
                text={alarm.text}
                side={`${fromUtc(alarm.startedAt)} to ${fromUtc(alarm.endedAt ?? '')}`}
              />
            ))}
          </ul>
        </details>
      )}
    </div>
  )
}
