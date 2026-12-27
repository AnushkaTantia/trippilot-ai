import { WifiOff } from 'lucide-react'
import { useSyncExternalStore } from 'react'

function subscribe(onChange: () => void) {
  window.addEventListener('online', onChange)
  window.addEventListener('offline', onChange)
  return () => {
    window.removeEventListener('online', onChange)
    window.removeEventListener('offline', onChange)
  }
}

function OfflineBanner() {
  const isOnline = useSyncExternalStore(subscribe, () => navigator.onLine)
  return (
    <div role="status">
      {!isOnline && (
        <p className="flex items-center justify-center gap-2 bg-accent-200 px-4 py-2.5 text-center text-base font-medium text-brand-950">
          <WifiOff aria-hidden className="size-5 shrink-0" />
          You are offline. You can read this page, but changes are not saved.
        </p>
      )}
    </div>
  )
}

export default OfflineBanner
