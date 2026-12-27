import { useCallback, useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router-dom'

import { useAuth } from '../../context/AuthContext'
import { useAction } from '../../hooks/useAction'
import { useLoad } from '../../hooks/useLoad'
import { fromUtc, money } from '../../lib/format'
import {
  addComment,
  getComments,
  getMembers,
  inviteMember,
  removeMember,
  saveWishes,
} from '../../services/tripDetailsService'
import type { Member } from '../../types/trip-details'
import {
  Card,
  Hint,
  inputClass,
  labelClass,
  Loading,
  primaryButton,
  Problem,
  secondaryButton,
} from '../ui/basics'

const ROLES = { OWNER: 'Owner', EDITOR: 'Can edit', VIEWER: 'Can view' }

function Wishes({ me, tripId }: { me: Member; tripId: number }) {
  const token = useAuth().token ?? ''
  const action = useAction()
  const [preferences, setPreferences] = useState(me.preferences ?? '')
  const [budget, setBudget] = useState(me.personalBudget?.toString() ?? '')
  const [isSaved, setIsSaved] = useState(false)

  function submit(event: FormEvent) {
    event.preventDefault()
    void action.run(async () => {
      await saveWishes(
        tripId,
        {
          preferences: preferences.trim() || null,
          personalBudget: budget ? Number(budget) : null,
        },
        token,
      )
      setIsSaved(true)
    })
  }

  return (
    <Card title="What would you like?">
      <form onSubmit={submit} className="space-y-4">
        <label className={labelClass}>
          Your wishes
          <textarea
            className={`${inputClass} mt-1.5`}
            rows={3}
            maxLength={500}
            placeholder="For example: one free afternoon, vegetarian food, no early mornings"
            value={preferences}
            onChange={(event) => {
              setPreferences(event.target.value)
              setIsSaved(false)
            }}
          />
        </label>
        <label className={labelClass}>
          Your own budget in ₹ (optional)
          <input
            type="number"
            inputMode="numeric"
            min={0}
            className={`${inputClass} mt-1.5`}
            value={budget}
            onChange={(event) => {
              setBudget(event.target.value)
              setIsSaved(false)
            }}
          />
        </label>
        <Problem text={action.error} />
        <button type="submit" className={secondaryButton} disabled={action.isBusy}>
          {isSaved ? 'Saved' : 'Save'}
        </button>
        <p className="text-sm text-slate-600">
          The group can see this, and the AI uses it when the plan is changed.
        </p>
      </form>
    </Card>
  )
}

function GroupPanel({ tripId }: { tripId: number }) {
  const token = useAuth().token ?? ''
  const navigate = useNavigate()
  const loadMembers = useCallback(() => getMembers(tripId, token), [tripId, token])
  const loadComments = useCallback(() => getComments(tripId, token), [tripId, token])
  const members = useLoad(loadMembers)
  const comments = useLoad(loadComments)
  const action = useAction()
  const [role, setRole] = useState('EDITOR')
  const [link, setLink] = useState<string | null>(null)
  const [text, setText] = useState('')

  if (!members.data) {
    return members.error ? (
      <Problem text={members.error} onRetry={members.reload} />
    ) : (
      <Loading cards={2} />
    )
  }

  const me = members.data.find((member) => member.you)
  const isOwner = me?.role === 'OWNER'

  function invite() {
    void action.run(async () => {
      const invitation = await inviteMember(tripId, role, token)
      setLink(`${window.location.origin}/join/${invitation.token}`)
    })
  }

  function remove(member: Member) {
    void action.run(async () => {
      await removeMember(tripId, member.userId, token)
      if (member.you) navigate('/trips')
      else members.reload()
    })
  }

  function comment(event: FormEvent) {
    event.preventDefault()
    void action.run(async () => {
      await addComment(tripId, text, token)
      setText('')
      comments.reload()
    })
  }

  return (
    <div className="grid items-start gap-5 lg:grid-cols-2">
      <Card title="Who is coming">
        <ul className="space-y-3">
          {members.data.map((member) => (
            <li key={member.userId} className="flex items-start justify-between gap-3">
              <div className="min-w-0">
                <p className="font-medium text-slate-900">
                  {member.name}
                  {member.you && ' (you)'}
                </p>
                <p className="text-slate-600">
                  {ROLES[member.role]}
                  {member.personalBudget != null &&
                    ` · budget ${money(member.personalBudget)}`}
                </p>
                {member.preferences && (
                  <p className="text-slate-600">{member.preferences}</p>
                )}
              </div>
              {member.role !== 'OWNER' && (isOwner || member.you) && (
                <button
                  type="button"
                  disabled={action.isBusy}
                  onClick={() => remove(member)}
                  className="shrink-0 rounded px-2 font-medium text-red-700 hover:underline"
                >
                  {member.you ? 'Leave' : 'Remove'}
                </button>
              )}
            </li>
          ))}
        </ul>

        {isOwner && (
          <div className="mt-5 border-t border-slate-100 pt-4">
            <p className="mb-3 font-medium">Invite someone</p>
            <div className="flex flex-col gap-2 sm:flex-row">
              <select
                aria-label="What the invited person can do"
                className={inputClass}
                value={role}
                onChange={(event) => setRole(event.target.value)}
              >
                <option value="EDITOR">Can edit the plan</option>
                <option value="VIEWER">Can view, vote and comment</option>
              </select>
              <button
                type="button"
                className={`${primaryButton} shrink-0`}
                disabled={action.isBusy}
                onClick={invite}
              >
                Create link
              </button>
            </div>
            {link && (
              <div className="mt-3">
                <input
                  aria-label="Invitation link"
                  readOnly
                  className={inputClass}
                  value={link}
                  onFocus={(event) => event.target.select()}
                />
                <p className="mt-1 text-sm text-slate-600">
                  Anyone with this link can join for the next 7 days.
                </p>
              </div>
            )}
          </div>
        )}
        <div className="mt-3">
          <Problem text={action.error} />
        </div>
      </Card>

      {me && <Wishes me={me} tripId={tripId} />}

      <div className="lg:col-span-2">
        <Card title="Discussion">
          <form onSubmit={comment} className="flex gap-2">
            <input
              aria-label="Comment"
              className={inputClass}
              maxLength={1000}
              placeholder="Write to the group"
              value={text}
              onChange={(event) => setText(event.target.value)}
            />
            <button
              type="submit"
              className={primaryButton}
              disabled={!text.trim() || action.isBusy}
            >
              Post
            </button>
          </form>
          {comments.data?.length === 0 && <Hint>No messages yet. Say hello to the group.</Hint>}
          <ul className="mt-4 space-y-3">
            {(comments.data ?? []).map((item) => (
              <li key={item.id}>
                <p className="text-slate-600">
                  <span className="font-medium text-slate-900">{item.author}</span>{' '}
                  {fromUtc(item.createdAt)}
                </p>
                <p className="whitespace-pre-wrap text-slate-800">{item.text}</p>
              </li>
            ))}
          </ul>
        </Card>
      </div>
    </div>
  )
}

export default GroupPanel
