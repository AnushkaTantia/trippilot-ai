import type { FormEvent, ReactNode } from 'react'

import { inputClass, labelClass, Page } from '../ui/basics'
import PasswordInput from '../ui/PasswordInput'

interface AccountFormProps {
  title: string
  text: ReactNode
  onSubmit?: (form: FormData) => void
  children: ReactNode
}

/** The look of all pages about signing in. */
export function AccountForm({ title, text, onSubmit, children }: AccountFormProps) {
  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    onSubmit?.(new FormData(event.currentTarget))
  }

  return (
    <div className="mx-auto max-w-lg">
      <Page title={title} text={text}>
        <form
          onSubmit={submit}
          className="space-y-5 rounded-2xl border border-slate-200 bg-white p-6 sm:p-8"
        >
          {children}
        </form>
      </Page>
    </div>
  )
}

/** The form field is "remember". */
export function StaySignedIn() {
  return (
    <label className="flex items-start gap-3 text-base text-slate-800">
      <input
        name="remember"
        type="checkbox"
        defaultChecked
        className="mt-0.5 size-5 shrink-0 accent-brand-700"
      />
      <span>
        Keep me signed in
        <span className="block text-sm text-slate-600">Not on a computer that others use too.</span>
      </span>
    </label>
  )
}

/** The form field is "code". */
export function CodeInput() {
  return (
    <label className={labelClass}>
      Code from the email
      <input
        name="code"
        inputMode="numeric"
        autoComplete="one-time-code"
        required
        autoFocus
        maxLength={10}
        pattern="[0-9 ]*"
        title="Six numbers"
        className={`${inputClass} mt-1.5 text-center text-2xl font-semibold tracking-[0.4em]`}
      />
    </label>
  )
}

/** The form fields are "password" and "repeated". */
export function NewPasswordFields({ label = 'Password' }: { label?: string }) {
  return (
    <>
      <div>
        <label htmlFor="password" className={labelClass}>
          {label}
        </label>
        <PasswordInput
          id="password"
          name="password"
          autoComplete="new-password"
          describedBy="password-rule"
          minLength={8}
          maxLength={72}
        />
        <p id="password-rule" className="mt-1.5 text-sm text-slate-600">
          At least 8 characters.
        </p>
      </div>
      <div>
        <label htmlFor="repeated" className={labelClass}>
          {label} again
        </label>
        <PasswordInput id="repeated" name="repeated" autoComplete="new-password" />
      </div>
    </>
  )
}
