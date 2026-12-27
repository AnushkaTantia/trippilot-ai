import type { Destination } from '../../lib/destinations'

interface DestinationPhotoProps {
  destination: Destination
  /** How wide the photo is on the screen, as in the "sizes" of an image. */
  sizes: string
  /** Leave it out where the name of the place is next to the photo. */
  hasDescription?: boolean
  className?: string
}

function DestinationPhoto({
  destination: { photo },
  sizes,
  hasDescription = false,
  className = '',
}: DestinationPhotoProps) {
  return (
    <img
      src={photo.small}
      srcSet={`${photo.small} 640w, ${photo.large} 1280w`}
      sizes={sizes}
      alt={hasDescription ? photo.alt : ''}
      loading="lazy"
      decoding="async"
      className={`bg-brand-50 object-cover ${className}`}
    />
  )
}

export default DestinationPhoto
