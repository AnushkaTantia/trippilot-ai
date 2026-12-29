import { useEffect, useRef, type FormEvent } from 'react'

import { useAuth } from '../../context/AuthContext'
import { useAction } from '../../hooks/useAction'
import { deleteAccount } from '../../services/authService'
import { dangerButton, labelClass, Problem, secondaryButton } from '../ui/basics'
import PasswordInput from '../ui/PasswordInput'

/** Says what is lost, and asks for the password. Show it by adding it to the page. */
function DeleteAccount({ onClose }: { onClose: () => void }) {
  const { token, logout } = useAuth()
  const action = useAction()
  const dialog = useRef<HTMLDialogElement>(null)

  useEffect(() => dialog.current?.showModal(), [])

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const password = String(new FormData(event.currentTarget).get('password'))
    void action.run(async () => {
      await deleteAccount(password, token ?? '')
      await logout('/goodbye')
    })
  }

  return (
    <dialog
      ref={dialog}
      aria-labelledby="delete-title"
      onCancel={(event) => {
        event.preventDefault()
        if (!action.isBusy) onClose()
      }}
      className="m-auto w-[calc(100%-2rem)] max-w-lg rounded-2xl bg-white p-0 shadow-2xl backdrop:bg-brand-950/60"
    >
      <form onSubmit={submit} className="space-y-4 p-6">
        <h2 id="delete-title" className="text-xl font-bold text-slate-900">
          Delete your account?
        </h2>
        <p className="font-medium text-red-800">This cannot be undone.</p>
        <ul className="list-disc space-y-2 pl-5 text-slate-700">
          <li>Your trips, plans, messages and preferences are deleted.</li>
          <li>A trip that you share stays for the others. If it is yours, one of them looks after it.</li>
          <li>
            Costs and bookings of shared trips stay for the others too, without your name, so that nobody pays
            too much.
          </li>
          <li>
            Tickets and hotels that you booked on other websites stay booked. Cancel them there if you do
            not need them.
          </li>
        </ul>
        <div>
          <label htmlFor="delete-password" className={labelClass}>
            Your password
          </label>
          <PasswordInput id="delete-password" name="password" autoComplete="current-password" />
        </div>
        <Problem text={action.error} />
        <div className="flex flex-col-reverse gap-3 pt-1 sm:flex-row sm:justify-end">
          <button type="button" onClick={onClose} disabled={action.isBusy} className={secondaryButton}>
            Keep my account
          </button>
          <button type="submit" disabled={action.isBusy} className={dangerButton}>
            {action.isBusy ? 'Deleting...' : 'Delete everything'}
          </button>
        </div>
      </form>
    </dialog>
  )
}

export default DeleteAccount
