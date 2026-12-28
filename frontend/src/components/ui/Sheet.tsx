import { X } from 'lucide-react'
import { useEffect, useId, useRef, type ReactNode } from 'react'

interface SheetProps {
  title: string
  text?: string
  /** Something is being saved. */
  isBusy: boolean
  /** Whether a click beside it closes it, too. Not when something would be lost. */
  isEasyToClose?: boolean
  /** Always in view at the bottom */
  footer?: ReactNode
  onClose: () => void
  children: ReactNode
}

/** A window for longer tasks. It fills the screen of a phone. Show it by adding it to the page. */
function Sheet({ title, text, isBusy, isEasyToClose = true, footer, onClose, children }: SheetProps) {
  const id = useId()
  const dialog = useRef<HTMLDialogElement>(null)

  useEffect(() => dialog.current?.showModal(), [])

  function close() {
    if (!isBusy && isEasyToClose) onClose()
  }

  return (
    <dialog
      ref={dialog}
      aria-labelledby={id}
      onCancel={(event) => {
        event.preventDefault()
        close()
      }}
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) close()
      }}
      className="h-dvh max-h-none w-full max-w-none flex-col overflow-hidden bg-slate-50 p-0 shadow-2xl backdrop:bg-brand-950/60 open:flex sm:m-auto sm:h-[88dvh] sm:max-w-3xl sm:rounded-2xl"
    >
      <header className="flex items-start justify-between gap-4 border-b border-slate-200 bg-white p-4 sm:px-6">
        <div>
          <h2 id={id} className="text-xl font-bold text-slate-900 sm:text-2xl">
            {title}
          </h2>
          {text && <p className="text-slate-600">{text}</p>}
        </div>
        <button
          type="button"
          aria-label="Close"
          disabled={isBusy}
          onClick={onClose}
          className="flex size-11 shrink-0 items-center justify-center rounded-full text-slate-700 hover:bg-slate-100 disabled:opacity-50"
        >
          <X aria-hidden className="size-6" />
        </button>
      </header>
      <div className="relative min-h-0 flex-1 space-y-4 overflow-y-auto overscroll-contain p-4 sm:p-6">
        {children}
      </div>
      {footer && <div className="border-t border-slate-200 bg-white p-4 sm:px-6">{footer}</div>}
    </dialog>
  )
}

export default Sheet
