import { Clock, DoorOpen, Globe, MapPin, Phone, Star, type LucideIcon } from 'lucide-react'
import type { ReactNode } from 'react'

import type { Facility, HotelInfo } from '../../types/planning'
import { textButton } from '../ui/basics'

const FACILITIES: Record<Facility, string> = {
  WIFI: 'WiFi',
  AIR_CONDITIONING: 'Air conditioning',
  BREAKFAST: 'Breakfast',
  RESTAURANT: 'Restaurant',
  PARKING: 'Parking',
  POOL: 'Swimming pool',
  LIFT: 'Lift',
  CARDS: 'Takes cards',
  UPI: 'Takes UPI',
}

function Fact({ icon: Icon, children }: { icon: LucideIcon; children: ReactNode }) {
  return (
    <li className="flex items-start gap-2">
      <Icon aria-hidden className="mt-1 size-4 shrink-0 text-slate-500" />
      <span className="min-w-0 break-words">{children}</span>
    </li>
  )
}

/** What the open map knows about a hotel. Shows nothing if that is nothing. */
function HotelFacts({ about, name }: { about: HotelInfo | null; name: string }) {
  if (!about) return null
  const times = [
    about.checkIn && `check in from ${about.checkIn}`,
    about.checkOut && `check out by ${about.checkOut}`,
  ].filter(Boolean)

  return (
    <div className="mt-2 text-slate-700">
      <ul className="space-y-1">
        {about.stars && <Fact icon={Star}>{about.stars} stars, says the map</Fact>}
        {about.address && <Fact icon={MapPin}>{about.address}</Fact>}
        {about.rooms && (
          <Fact icon={DoorOpen}>{about.rooms === 1 ? '1 room' : `${about.rooms} rooms in the house`}</Fact>
        )}
        {times.length > 0 && (
          <Fact icon={Clock}>{times.join(', ').replace(/^c/, 'C')}</Fact>
        )}
        {about.phone && (
          <Fact icon={Phone}>
            <a href={`tel:${about.phone.replace(/[^+\d]/g, '')}`} className={`${textButton} min-h-8`}>
              {about.phone}
              <span className="sr-only"> (call {name})</span>
            </a>
          </Fact>
        )}
        {about.website && (
          <Fact icon={Globe}>
            <a
              href={about.website}
              target="_blank"
              rel="noopener noreferrer nofollow"
              className={`${textButton} min-h-8`}
            >
              Website of the hotel<span className="sr-only"> {name} (opens in a new tab)</span>
            </a>
          </Fact>
        )}
      </ul>
      {about.facilities.length > 0 && (
        <ul className="mt-2 flex flex-wrap gap-1.5" aria-label="What the hotel has">
          {about.facilities.map((facility) => (
            <li key={facility} className="rounded-full bg-slate-100 px-3 py-1 text-sm text-slate-800">
              {FACILITIES[facility]}
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}

export default HotelFacts
