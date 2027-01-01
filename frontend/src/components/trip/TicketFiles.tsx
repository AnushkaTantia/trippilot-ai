import { Download, FileText, Image, Paperclip, Trash2 } from 'lucide-react'
import { useId, useState } from 'react'

import { useAuth } from '../../context/AuthContext'
import { useAction } from '../../hooks/useAction'
import { saveBlob } from '../../lib/dataFile'
import { fileSize, prepared } from '../../lib/ticketFiles'
import { addTicketFile, deleteTicketFile, openTicketFile } from '../../services/ticketService'
import type { TicketFile } from '../../types/trip-details'
import ConfirmDialog from '../ui/ConfirmDialog'
import { Problem, secondaryButton } from '../ui/basics'

interface TicketFilesProps {
  tripId: number
  /** The booking to which new files belong, or null for the whole trip */
  bookingId: number | null
  files: TicketFile[]
  /** Whether the user may also delete what others added */
  isOwner: boolean
  addLabel: string
  onChange: () => void
}

const iconButton =
  'flex size-11 shrink-0 items-center justify-center rounded-full text-slate-600 hover:bg-slate-100 hover:text-slate-900 disabled:opacity-50'

/** Tickets and vouchers as PDF or photo: open them, save them on the phone, add more. */
function TicketFiles({ tripId, bookingId, files, isOwner, addLabel, onChange }: TicketFilesProps) {
  const token = useAuth().token ?? ''
  const action = useAction()
  const input = useId()
  const [unwanted, setUnwanted] = useState<TicketFile | null>(null)

  function add(chosen: FileList | null) {
    // The list is empty as soon as the field is.
    const list = [...(chosen ?? [])]
    void action.run(async () => {
      try {
        for (const file of list) {
          await addTicketFile(tripId, { content: await prepared(file), name: file.name, bookingId }, token)
        }
      } finally {
        onChange()
      }
    })
  }

  function open(file: TicketFile) {
    // Browsers only allow a new window at the moment of the click.
    const page = window.open('', '_blank')
    void action.run(async () => {
      try {
        const content = await openTicketFile(tripId, file.id, token)
        if (!page) {
          saveBlob(file.name, content)
          return
        }
        page.opener = null
        const address = URL.createObjectURL(content)
        page.location.replace(address)
        setTimeout(() => URL.revokeObjectURL(address), 60_000)
      } catch (error) {
        page?.close()
        throw error
      }
    })
  }

  const save = (file: TicketFile) =>
    void action.run(async () => saveBlob(file.name, await openTicketFile(tripId, file.id, token)))

  const remove = () =>
    void action.run(async () => {
      if (!unwanted) return
      await deleteTicketFile(tripId, unwanted.id, token)
      setUnwanted(null)
      onChange()
    })

  return (
    <div>
      {files.length > 0 && (
        <ul className="mb-3 divide-y divide-slate-100 rounded-xl border border-slate-200">
          {files.map((file) => {
            const Icon = file.contentType === 'application/pdf' ? FileText : Image
            return (
              <li key={file.id} className="flex items-center gap-1 py-1 pl-1 pr-2">
                <button
                  type="button"
                  disabled={action.isBusy}
                  onClick={() => open(file)}
                  className="flex min-h-12 min-w-0 flex-1 items-center gap-3 rounded-lg px-3 py-2 text-left hover:bg-slate-50"
                >
                  <Icon aria-hidden className="size-6 shrink-0 text-brand-700" strokeWidth={1.75} />
                  <span className="min-w-0">
                    <span className="block font-semibold break-words text-brand-700">{file.name}</span>
                    <span className="block text-sm text-slate-600">
                      {fileSize(file.size)}
                      {!file.mine && `, added by ${file.addedBy}`}
                    </span>
                  </span>
                </button>
                <button
                  type="button"
                  title="Save on this device"
                  aria-label={`Save ${file.name} on this device`}
                  disabled={action.isBusy}
                  onClick={() => save(file)}
                  className={iconButton}
                >
                  <Download aria-hidden className="size-5" />
                </button>
                {(file.mine || isOwner) && (
                  <button
                    type="button"
                    title="Delete"
                    aria-label={`Delete ${file.name}`}
                    disabled={action.isBusy}
                    onClick={() => setUnwanted(file)}
                    className={iconButton}
                  >
                    <Trash2 aria-hidden className="size-5" />
                  </button>
                )}
              </li>
            )
          })}
        </ul>
      )}
      <input
        id={input}
        type="file"
        multiple
        accept="application/pdf,image/jpeg,image/png,image/webp"
        disabled={action.isBusy}
        className="peer sr-only"
        onChange={(event) => {
          add(event.target.files)
          event.target.value = ''
        }}
      />
      <label
        htmlFor={input}
        className={`${secondaryButton} cursor-pointer peer-focus-visible:outline-3 peer-focus-visible:outline-offset-2 peer-focus-visible:outline-accent-500 peer-disabled:opacity-50`}
      >
        <Paperclip aria-hidden className="size-4.5" />
        <span aria-live="polite">{action.isBusy ? 'One moment...' : addLabel}</span>
      </label>
      {action.error && (
        <div className="mt-3">
          <Problem text={action.error} />
        </div>
      )}
      <ConfirmDialog
        isOpen={unwanted !== null}
        title="Delete this file?"
        description={`"${unwanted?.name}" will be gone for everybody on the trip. The booking itself stays as it is.`}
        confirmLabel="Delete file"
        isLoading={action.isBusy}
        error={action.error}
        onConfirm={remove}
        onCancel={() => setUnwanted(null)}
      />
    </div>
  )
}

export default TicketFiles
