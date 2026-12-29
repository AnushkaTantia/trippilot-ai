import { Notice } from '../ui/basics'

/** Copies for testing may send no emails. Then VITE_EMAIL_NOTE says where to look instead. */
function EmailNote() {
  const note: string | undefined = import.meta.env.VITE_EMAIL_NOTE
  return note ? <Notice tone="warning">{note}</Notice> : null
}

export default EmailNote
