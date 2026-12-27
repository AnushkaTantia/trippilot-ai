import { useEffect, useRef } from 'react'

import { dangerButton, primaryButton, Problem, secondaryButton } from './basics'

interface ConfirmDialogProps {
  isOpen: boolean
  title: string
  description: string
  confirmLabel?: string
  busyLabel?: string
  /** Deleting and cancelling look like a warning; other actions do not. */
  isDestructive?: boolean
  isLoading?: boolean
  error?: string | null
  onConfirm: () => void
  onCancel: () => void
}

/** The browser's own dialog keeps the keyboard inside it and closes with Escape. */
export default function ConfirmDialog({
  isOpen,
  title,
  description,
  confirmLabel = 'Confirm',
  busyLabel = 'One moment...',
  isDestructive = true,
  isLoading = false,
  error = null,
  onConfirm,
  onCancel,
}: ConfirmDialogProps) {
  const dialog = useRef<HTMLDialogElement>(null)

  useEffect(() => {
    if (isOpen) dialog.current?.showModal()
    else dialog.current?.close()
  }, [isOpen])

  return (
    <dialog
      ref={dialog}
      role="alertdialog"
      aria-labelledby="confirm-title"
      aria-describedby="confirm-description"
      onCancel={(event) => {
        event.preventDefault()
        if (!isLoading) onCancel()
      }}
      onMouseDown={(event) => {
        if (event.target === event.currentTarget && !isLoading) onCancel()
      }}
      className="m-auto w-[calc(100%-2rem)] max-w-md rounded-2xl bg-white p-0 shadow-2xl backdrop:bg-brand-950/60"
    >
      <div className="space-y-3 p-6">
        <h2 id="confirm-title" className="text-xl font-bold text-slate-900">
          {title}
        </h2>
        <p id="confirm-description" className="text-base text-slate-600">
          {description}
        </p>
        <Problem text={error} />
        <div className="flex flex-col-reverse gap-3 pt-3 sm:flex-row sm:justify-end">
          <button type="button" onClick={onCancel} disabled={isLoading} className={secondaryButton}>
            Go back
          </button>
          <button
            type="button"
            onClick={onConfirm}
            disabled={isLoading}
            className={isDestructive ? dangerButton : primaryButton}
          >
            {isLoading ? busyLabel : confirmLabel}
          </button>
        </div>
      </div>
    </dialog>
  )
}
