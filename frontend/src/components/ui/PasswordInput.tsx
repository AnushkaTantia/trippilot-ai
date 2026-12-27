import { Eye, EyeOff } from 'lucide-react'
import { useState } from 'react'

import { inputClass } from './basics'

interface PasswordInputProps {
  id: string
  name: string
  autoComplete: 'current-password' | 'new-password'
  describedBy?: string
  minLength?: number
  maxLength?: number
}

/** A password box that can show what was typed. */
function PasswordInput({ describedBy, ...input }: PasswordInputProps) {
  const [isShown, setIsShown] = useState(false)
  const Icon = isShown ? EyeOff : Eye

  return (
    <div className="relative mt-1.5">
      <input
        {...input}
        type={isShown ? 'text' : 'password'}
        aria-describedby={describedBy}
        required
        className={`${inputClass} pr-12`}
      />
      <button
        type="button"
        aria-label={isShown ? 'Hide password' : 'Show password'}
        onClick={() => setIsShown((shown) => !shown)}
        className="absolute inset-y-0 right-0 flex w-12 items-center justify-center rounded-xl text-slate-500 hover:text-slate-900"
      >
        <Icon aria-hidden className="size-5" />
      </button>
    </div>
  )
}

export default PasswordInput
