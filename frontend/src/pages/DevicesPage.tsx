import { Monitor, Smartphone } from 'lucide-react'
import { useCallback } from 'react'
import { Link } from 'react-router-dom'

import { Card, Loading, Page, Problem, secondaryButton, textButton } from '../components/ui/basics'
import { useAuth } from '../context/AuthContext'
import { useAction } from '../hooks/useAction'
import { useLoad } from '../hooks/useLoad'
import { getDevices, signOutDevice, signOutOtherDevices } from '../services/authService'

const moment = new Intl.DateTimeFormat('en-IN', {
  day: 'numeric',
  month: 'short',
  hour: 'numeric',
  minute: '2-digit',
})

/** Where this person is signed in, and how to end it. */
function DevicesPage() {
  const token = useAuth().token ?? ''
  const devices = useLoad(useCallback(() => getDevices(token), [token]))
  const action = useAction()

  function end(request: () => Promise<void>) {
    void action.run(async () => {
      await request()
      devices.reload()
    })
  }

  const others = devices.data?.filter((device) => !device.current).length ?? 0

  return (
    <Page
      title="Where you are signed in"
      text="Lost a phone, or used a computer that is not yours? Sign out there from here."
      back={{ to: '/account', label: 'My account' }}
      isNarrow
    >
      <div className="space-y-5">
        <Problem text={devices.error} onRetry={devices.reload} />
        <Problem text={action.error} />
        {!devices.data && !devices.error && <Loading />}
        {devices.data && (
          <Card>
            <ul className="divide-y divide-slate-100">
              {devices.data.map((device) => {
                const Icon = /Android|iPhone|iPad/.test(device.name) ? Smartphone : Monitor
                return (
                  <li key={device.id} className="flex flex-wrap items-center gap-4 py-4 first:pt-0 last:pb-0">
                    <span className="flex size-11 items-center justify-center rounded-full bg-brand-50 text-brand-700">
                      <Icon aria-hidden className="size-5" />
                    </span>
                    <div className="min-w-0 flex-1">
                      <p className="font-semibold text-slate-900">{device.name}</p>
                      <p className="text-slate-600">
                        {device.current
                          ? 'This device'
                          : `Last used ${moment.format(new Date(device.lastUsedAt))}`}
                      </p>
                    </div>
                    {!device.current && (
                      <button
                        type="button"
                        disabled={action.isBusy}
                        aria-label={`Sign out on ${device.name}`}
                        className={secondaryButton}
                        onClick={() => end(() => signOutDevice(device.id, token))}
                      >
                        Sign out
                      </button>
                    )}
                  </li>
                )
              })}
            </ul>
          </Card>
        )}
        {others > 1 && (
          <button
            type="button"
            disabled={action.isBusy}
            className={secondaryButton}
            onClick={() => end(() => signOutOtherDevices(token))}
          >
            Sign out on all other devices
          </button>
        )}
        <p className="text-slate-600">
          Do you see a device that you do not know?{' '}
          <Link to="/account" className={textButton}>
            Change your password
          </Link>
          . That signs out all other devices too.
        </p>
      </div>
    </Page>
  )
}

export default DevicesPage
