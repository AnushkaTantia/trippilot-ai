import { Page, textButton } from '../components/ui/basics'
import DestinationPhoto from '../components/destinations/DestinationPhoto'
import { DESTINATIONS } from '../lib/destinations'

/** The licences of the photos ask for the name of the photographer, the licence and what was changed. */
function CreditsPage() {
  return (
    <Page
      title="Photo credits"
      text="Thank you to the photographers who share their work on Wikimedia Commons. We made the photos smaller, and pages may show only a part of them."
    >
      <ul className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
        {DESTINATIONS.map((destination) => {
          const { id, name, photo } = destination
          return (
            <li key={id} className="overflow-hidden rounded-2xl border border-slate-200 bg-white">
              <DestinationPhoto
                destination={destination}
                sizes="(min-width: 1024px) 360px, (min-width: 640px) 50vw, 100vw"
                hasDescription
                className="aspect-3/2 w-full"
              />
              <div className="p-5">
                <h2 className="text-lg font-semibold">{name}</h2>
                <p className="text-slate-700">Photo by {photo.author}</p>
                <p className="mt-2 flex flex-wrap gap-x-5 gap-y-1 text-sm">
                  <a href={photo.page} target="_blank" rel="noopener noreferrer" className={textButton}>
                    Original photo
                  </a>
                  <a
                    href={photo.licenseUrl}
                    target="_blank"
                    rel="license noopener noreferrer"
                    className={textButton}
                  >
                    {photo.license}
                  </a>
                </p>
              </div>
            </li>
          )
        })}
      </ul>
      <p className="mt-8 max-w-2xl text-slate-600">
        Photos of sights on the Explore page also come from Wikimedia Commons. Each one has its
        photographer and licence next to it.
      </p>
    </Page>
  )
}

export default CreditsPage
