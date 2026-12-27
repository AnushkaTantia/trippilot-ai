import type { Destination } from '../../lib/destinations'
import DestinationPhoto from './DestinationPhoto'

/** A photo behind white text. It fades into the dark colour where the text is, so that it stays readable. */
function PhotoBackdrop({ destination }: { destination: Destination }) {
  return (
    <div aria-hidden className="absolute inset-0 overflow-hidden">
      <DestinationPhoto
        destination={destination}
        sizes="(min-width: 1024px) 60vw, 100vw"
        className="absolute inset-y-0 right-0 size-full lg:w-3/5"
      />
      <div className="absolute inset-0 bg-brand-900/75 lg:bg-transparent lg:bg-linear-to-r lg:from-brand-900 lg:from-42% lg:via-brand-900/70 lg:via-65% lg:to-brand-900/25" />
    </div>
  )
}

export default PhotoBackdrop
