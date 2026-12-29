import type { ReactNode } from 'react'

import { textButton } from '../ui/basics'

function Box({ name, children }: { name: string; children: ReactNode }) {
  return (
    <label className="flex items-start gap-3 text-base text-slate-800">
      <input name={name} type="checkbox" required className="mt-0.5 size-5 shrink-0 accent-brand-700" />
      <span>{children}</span>
    </label>
  )
}

/** In a new tab, so that nothing that was typed is lost. */
function Text({ to, children }: { to: string; children: ReactNode }) {
  return (
    <a href={to} target="_blank" className={textButton}>
      {children}
    </a>
  )
}

/** Both start empty: people have to say yes themselves. */
function ConsentBoxes() {
  return (
    <div className="space-y-3">
      <Box name="terms">
        I am 18 or older, and I agree to the <Text to="/terms">terms of use</Text>.
      </Box>
      <Box name="privacy">
        TripPilot may use my data to plan my trips, as the <Text to="/privacy">privacy policy</Text> says.
        <span className="block text-sm text-slate-600">
          No advertising, no selling. You can delete everything at any time.
        </span>
      </Box>
    </div>
  )
}

export default ConsentBoxes
