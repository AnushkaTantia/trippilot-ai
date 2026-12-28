import {
  BedDouble,
  BusFront,
  CalendarHeart,
  CarTaxiFront,
  Circle,
  Luggage,
  MapPin,
  Plane,
  TrainFront,
  Utensils,
  type LucideIcon,
} from 'lucide-react'

const TYPES: Record<string, [LucideIcon, string]> = {
  TRAVEL: [Luggage, 'bg-brand-50 text-brand-700'],
  FLIGHT: [Plane, 'bg-brand-50 text-brand-700'],
  TRAIN: [TrainFront, 'bg-brand-50 text-brand-700'],
  BUS: [BusFront, 'bg-brand-50 text-brand-700'],
  CAB: [CarTaxiFront, 'bg-slate-100 text-slate-700'],
  STAY: [BedDouble, 'bg-indigo-50 text-indigo-700'],
  HOTEL: [BedDouble, 'bg-indigo-50 text-indigo-700'],
  VISIT: [MapPin, 'bg-accent-100 text-accent-700'],
  MEAL: [Utensils, 'bg-orange-50 text-orange-700'],
  EVENT: [CalendarHeart, 'bg-emerald-50 text-emerald-700'],
  RESTAURANT: [Utensils, 'bg-orange-50 text-orange-700'],
}

/** Shows what kind of thing an entry is. The text beside it says the same, so it is hidden from screen readers. */
export function TypeIcon({ type, isLarge = false }: { type: string; isLarge?: boolean }) {
  const [Icon, colors] = TYPES[type] ?? [Circle, 'bg-slate-100 text-slate-600']
  return (
    <span
      aria-hidden
      className={`flex shrink-0 items-center justify-center rounded-full ${colors} ${
        isLarge ? 'size-12' : 'size-9'
      }`}
    >
      <Icon className={isLarge ? 'size-6' : 'size-4.5'} strokeWidth={2} />
    </span>
  )
}
