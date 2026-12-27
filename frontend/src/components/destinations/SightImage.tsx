import type { SightPhoto } from '../../types/destination'

/** Free photos may be used as long as their maker and licence are named. */
export function PhotoCredit({ photo }: { photo: SightPhoto }) {
  return (
    <>
      <a
        href={photo.page ?? undefined}
        target="_blank"
        rel="noopener noreferrer"
        className="hover:underline"
      >
        {photo.author}
      </a>
      ,{' '}
      <a
        href={photo.licenseUrl ?? undefined}
        target="_blank"
        rel="license noopener noreferrer"
        className="hover:underline"
      >
        {photo.license}
      </a>
    </>
  )
}

/** The name of the sight is always next to its photo, so the photo needs no description. */
function SightImage({ photo, className = '' }: { photo: SightPhoto; className?: string }) {
  return (
    <img
      src={photo.url}
      alt=""
      loading="lazy"
      decoding="async"
      referrerPolicy="no-referrer"
      className={`bg-brand-50 object-cover ${className}`}
    />
  )
}

export default SightImage
