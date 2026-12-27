import { Link } from 'react-router-dom'

import { seasonText, type Destination } from '../../lib/destinations'
import DestinationPhoto from './DestinationPhoto'

interface DestinationCardProps {
  destination: Destination
  isLarge?: boolean
  /** Where the card leads, or what it does. */
  to?: string
  onChoose?: () => void
}

/** A photo of a place with its name. The whole card can be clicked. */
function DestinationCard({ destination, isLarge = false, to, onChoose }: DestinationCardProps) {
  const { name, state, line, months } = destination
  const cover = 'text-left after:absolute after:inset-0 after:rounded-2xl'

  return (
    <article
      className={`group relative flex min-h-64 flex-col justify-end overflow-hidden rounded-2xl bg-brand-900 text-white ${
        isLarge ? 'sm:col-span-2 sm:row-span-2 sm:min-h-96' : ''
      }`}
    >
      <DestinationPhoto
        destination={destination}
        sizes={
          isLarge
            ? '(min-width: 1024px) 560px, 100vw'
            : '(min-width: 1024px) 270px, (min-width: 640px) 50vw, 100vw'
        }
        className="absolute inset-0 size-full transition duration-500 group-hover:scale-105"
      />
      <div
        className={`absolute inset-0 bg-linear-to-t from-brand-950/95 to-transparent ${
          isLarge ? 'via-brand-950/60 via-25% to-55%' : 'via-brand-950/75 via-45% to-85%'
        }`}
      />
      <div className={`relative ${isLarge ? 'p-5 sm:p-7' : 'p-5'}`}>
        <h3 className={`font-bold leading-tight ${isLarge ? 'text-3xl sm:text-4xl' : 'text-2xl'}`}>
          {to ? (
            <Link to={to} className={cover}>
              {name}
            </Link>
          ) : (
            <button type="button" onClick={onChoose} className={cover}>
              {name}
            </button>
          )}
        </h3>
        {state !== name && <p className="text-sm text-brand-100">{state}</p>}
        <p className={`mt-1.5 leading-snug ${isLarge ? 'text-lg' : ''}`}>{line}</p>
        <p className="mt-1.5 text-sm text-brand-100">Best from {seasonText(months)}</p>
      </div>
    </article>
  )
}

export default DestinationCard
