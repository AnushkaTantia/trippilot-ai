import { Download, MonitorSmartphone } from 'lucide-react'
import { useRef, useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'

import ChangeEmail from '../components/account/ChangeEmail'
import DeleteAccount from '../components/account/DeleteAccount'
import { NewPasswordFields } from '../components/account/parts'
import {
  Card,
  inputClass,
  labelClass,
  Notice,
  Page,
  primaryButton,
  Problem,
  secondaryButton,
  textButton,
} from '../components/ui/basics'
import PasswordInput from '../components/ui/PasswordInput'
import { useAuth } from '../context/AuthContext'
import { useAction } from '../hooks/useAction'
import { readablePage, saveFile } from '../lib/dataFile'
import { changePassword, getMyData, saveName } from '../services/authService'

function NameForm() {
  const { user, token, reloadUser } = useAuth()
  const action = useAction()
  const [isSaved, setIsSaved] = useState(false)

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    void action.run(async () => {
      await saveName(String(form.get('firstName')), String(form.get('lastName')), token ?? '')
      await reloadUser()
      setIsSaved(true)
    })
  }

  return (
    <form onSubmit={submit} onChange={() => setIsSaved(false)} className="space-y-5">
      <div className="grid gap-5 sm:grid-cols-2">
        <label className={labelClass}>
          First name
          <input
            name="firstName"
            autoComplete="given-name"
            defaultValue={user?.firstName ?? ''}
            required
            maxLength={100}
            className={`${inputClass} mt-1.5`}
          />
        </label>
        <label className={labelClass}>
          Last name
          <input
            name="lastName"
            autoComplete="family-name"
            defaultValue={user?.lastName ?? ''}
            maxLength={100}
            className={`${inputClass} mt-1.5`}
          />
        </label>
      </div>
      <p className="text-slate-600">People who travel with you see this name.</p>
      <Problem text={action.error} />
      <button type="submit" disabled={action.isBusy} className={primaryButton}>
        {isSaved ? 'Saved' : 'Save name'}
      </button>
    </form>
  )
}

function PasswordForm() {
  const token = useAuth().token ?? ''
  const action = useAction()
  const [isOpen, setIsOpen] = useState(false)
  const [isSaved, setIsSaved] = useState(false)
  const [mismatch, setMismatch] = useState<string | null>(null)

  if (!isOpen) {
    return (
      <div className="space-y-4">
        {isSaved && (
          <Notice tone="success">
            Your new password works now. You are signed out on all other devices.
          </Notice>
        )}
        <button type="button" className={secondaryButton} onClick={() => setIsOpen(true)}>
          Change password
        </button>
      </div>
    )
  }

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const password = String(form.get('password'))
    if (password !== form.get('repeated')) {
      setMismatch('The two new passwords are not the same.')
      return
    }
    setMismatch(null)
    void action.run(async () => {
      await changePassword(String(form.get('current')), password, token)
      setIsSaved(true)
      setIsOpen(false)
    })
  }

  return (
    <form onSubmit={submit} className="space-y-5">
      <div>
        <label htmlFor="current" className={labelClass}>
          The password that you use now
        </label>
        <PasswordInput id="current" name="current" autoComplete="current-password" />
        <p className="mt-2">
          <Link to="/forgot-password" className={textButton}>
            Forgot it?
          </Link>
        </p>
      </div>
      <NewPasswordFields label="New password" />
      <Problem text={mismatch ?? action.error} />
      <div className="flex flex-wrap items-center gap-x-6 gap-y-3">
        <button type="submit" disabled={action.isBusy} className={primaryButton}>
          {action.isBusy ? 'Saving...' : 'Save new password'}
        </button>
        <button
          type="button"
          className={textButton}
          onClick={() => {
            action.clearError()
            setIsOpen(false)
          }}
        >
          Keep my old password
        </button>
      </div>
    </form>
  )
}

function MyData() {
  const token = useAuth().token ?? ''
  const action = useAction()

  function download(isReadable: boolean) {
    void action.run(async () => {
      const data = await getMyData(token)
      if (isReadable) {
        const day = new Intl.DateTimeFormat('en-IN', { dateStyle: 'long' }).format(new Date())
        saveFile('trippilot-my-data.html', 'text/html', readablePage(data, day))
      } else {
        saveFile('trippilot-my-data.json', 'application/json', JSON.stringify(data, null, 2))
      }
    })
  }

  return (
    <div className="space-y-4">
      <p className="text-slate-600">
        Get a copy of everything we know about you: your trips, bookings, costs, comments and messages.
      </p>
      <Problem text={action.error} />
      <div className="flex flex-wrap items-center gap-x-6 gap-y-3">
        <button
          type="button"
          disabled={action.isBusy}
          className={secondaryButton}
          onClick={() => download(true)}
        >
          <Download aria-hidden className="size-5" />
          {action.isBusy ? 'Preparing...' : 'Download my data'}
        </button>
        <button
          type="button"
          disabled={action.isBusy}
          className={textButton}
          onClick={() => download(false)}
        >
          For other programs (JSON)
        </button>
      </div>
    </div>
  )
}

function AccountPage() {
  const [isDeleting, setIsDeleting] = useState(false)
  const deleteButton = useRef<HTMLButtonElement>(null)

  return (
    <Page title="My account" text="Your name, how you sign in, and your data." isNarrow>
      <div className="space-y-5">
        <Card title="Name">
          <NameForm />
        </Card>
        <Card title="Email address">
          <ChangeEmail />
        </Card>
        <Card title="Password">
          <PasswordForm />
        </Card>
        <Card title="Where you are signed in">
          <p className="mb-4 text-slate-600">
            Lost a phone, or used a computer that is not yours? Sign out there from here.
          </p>
          <Link to="/devices" className={secondaryButton}>
            <MonitorSmartphone aria-hidden className="size-5" />
            See my devices
          </Link>
        </Card>
        <Card title="Your data">
          <MyData />
        </Card>
        <Card title="Delete account">
          <p className="mb-4 text-slate-600">
            Deletes your account and your data for good. You may want to download your data first.
          </p>
          <button
            ref={deleteButton}
            type="button"
            className={`${secondaryButton} text-red-700! hover:border-red-600!`}
            onClick={() => setIsDeleting(true)}
          >
            Delete my account
          </button>
        </Card>
      </div>
      {isDeleting && (
        <DeleteAccount
          onClose={() => {
            setIsDeleting(false)
            deleteButton.current?.focus()
          }}
        />
      )}
    </Page>
  )
}

export default AccountPage
