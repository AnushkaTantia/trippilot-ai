import { Check, Compass, Map as MapIcon, MapPin, Plus, Search } from 'lucide-react'
import { useRef, useState, type FormEvent } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'

import DestinationCard from '../components/destinations/DestinationCard'
import DestinationMap from '../components/destinations/DestinationMap'
import { EmptyState, inputClass, Loading, Page, primaryButton, Problem, secondaryButton, textButton } from '../components/ui/basics'
import { useAuth } from '../context/AuthContext'
import { useAction } from '../hooks/useAction'
import { DESTINATIONS } from '../lib/destinations'
import { placeName, toActivity } from '../lib/places'
import { getSightPhotos, searchDestinations, searchPlaces } from '../services/destinationService'
import { addTripActivities } from '../services/tripActivityService'
import type { DestinationSearchResult, PlaceSearchResult, SightPhoto } from '../types/destination'

/** "tourism.attraction.viewpoint" becomes "viewpoint". Words that fit every place are left out. */
function kindsOf(place: PlaceSearchResult): string[] {
  const words = place.categories.map((category) =>
    (category.split('.').at(-1) ?? '').replaceAll('_', ' '),
  )
  return [...new Set(words)].filter(
    (word) => !['', 'tourism', 'sights', 'attraction'].includes(word),
  )
}

function distance(meters: number): string {
  return meters >= 1000 ? `${(meters / 1000).toFixed(1)} km away` : `${meters} m away`
}

const townName = (town: DestinationSearchResult) => town.name || town.city || 'This place'

const townArea = (town: DestinationSearchResult) =>
  [...new Set([town.city, town.state, town.country])]
    .filter((part) => part && part !== town.name)
    .join(', ')

function SightImage({ photo, isLoading }: { photo?: SightPhoto; isLoading: boolean }) {
  if (!photo) {
    return (
      <div
        className={`flex h-44 items-center justify-center bg-brand-50 text-brand-600 ${isLoading ? 'animate-pulse' : ''}`}
      >
        <MapPin aria-hidden className="size-9" strokeWidth={1.5} />
      </div>
    )
  }
  return (
    <figure>
      <img
        src={photo.url}
        alt=""
        loading="lazy"
        decoding="async"
        referrerPolicy="no-referrer"
        className="h-44 w-full object-cover"
      />
      <figcaption className="truncate px-5 pt-2 text-xs text-slate-600">
        Photo:{' '}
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
      </figcaption>
    </figure>
  )
}

interface PlaceCardProps {
  place: PlaceSearchResult
  photo?: SightPhoto
  isLoadingPhotos: boolean
  isChosen: boolean
  isOnMap: boolean
  onToggle: () => void
  onShow: () => void
}

function PlaceCard({
  place,
  photo,
  isLoadingPhotos,
  isChosen,
  isOnMap,
  onToggle,
  onShow,
}: PlaceCardProps) {
  const facts = [
    ...kindsOf(place),
    ...(place.distanceMeters === null ? [] : [distance(place.distanceMeters)]),
  ]
  return (
    <li
      className={`flex flex-col overflow-hidden rounded-2xl border bg-white transition ${
        isChosen || isOnMap ? 'border-brand-700' : 'border-slate-200'
      }`}
    >
      <SightImage photo={photo} isLoading={isLoadingPhotos} />
      <div className="flex flex-1 flex-col p-5 pt-3">
        <h3 className="text-lg font-semibold text-slate-900">{placeName(place)}</h3>
        {facts.length > 0 && (
          <p className="mt-0.5 text-sm text-slate-600 first-letter:uppercase">{facts.join(', ')}</p>
        )}
        {place.formattedAddress && (
          <p className="mt-2 line-clamp-2 text-sm text-slate-600">{place.formattedAddress}</p>
        )}
        <div className="mt-auto flex flex-wrap items-center gap-x-5 gap-y-3 pt-4">
          <button
            type="button"
            aria-pressed={isChosen}
            aria-label={`${isChosen ? 'Chosen' : 'Choose'}: ${placeName(place)}`}
            onClick={onToggle}
            className={isChosen ? primaryButton : secondaryButton}
          >
            {isChosen ? (
              <Check aria-hidden className="size-5" />
            ) : (
              <Plus aria-hidden className="size-5" />
            )}
            {isChosen ? 'Chosen' : 'Choose'}
          </button>
          {place.latitude !== null && place.longitude !== null && (
            <button
              type="button"
              aria-label={`Show ${placeName(place)} on the map`}
              onClick={onShow}
              className={textButton}
            >
              <MapIcon aria-hidden className="size-4.5" />
              Map
            </button>
          )}
        </div>
      </div>
    </li>
  )
}

function DestinationsPage() {
  const token = useAuth().token ?? ''
  const navigate = useNavigate()
  const targetTripId =
    (useLocation().state as { targetTripId?: number } | null)?.targetTripId ?? null

  const [query, setQuery] = useState('')
  const [towns, setTowns] = useState<DestinationSearchResult[] | null>(null)
  const [town, setTown] = useState<DestinationSearchResult | null>(null)
  const [places, setPlaces] = useState<PlaceSearchResult[] | null>(null)
  // null while they are being found
  const [photos, setPhotos] = useState<Record<string, SightPhoto> | null>(null)
  const [chosen, setChosen] = useState<string[]>([])
  const [onMap, setOnMap] = useState<string | null>(null)
  const searching = useAction()
  const loading = useAction()
  const adding = useAction()
  const map = useRef<HTMLDivElement>(null)
  const openTown = useRef('')

  function open(next: DestinationSearchResult) {
    setTown(next)
    setPlaces(null)
    setChosen([])
    setOnMap(null)
    setPhotos(null)
    openTown.current = next.placeId
    void loading.run(async () => {
      setPlaces(await searchPlaces(next.placeId, token))
      const found = await getSightPhotos(next.placeId, townName(next), token).catch(() => ({}))
      // Somebody may have opened another town in the meantime.
      if (openTown.current === next.placeId) setPhotos(found)
    })
  }

  function search(text: string) {
    setQuery(text)
    setTowns(null)
    setTown(null)
    setPlaces(null)
    setChosen([])
    void searching.run(async () => {
      const found = await searchDestinations(text.trim(), token)
      setTowns(found)
      // With one answer there is nothing to choose.
      if (found.length === 1) open(found[0])
    })
  }

  function submit(event: FormEvent) {
    event.preventDefault()
    search(query)
  }

  function use() {
    const selected = (places ?? []).filter((place) => chosen.includes(place.placeId))
    if (!targetTripId) {
      navigate('/trips/new', { state: { selectedPlaces: selected } })
      return
    }
    void adding.run(async () => {
      await addTripActivities(targetTripId, { activities: selected.map(toActivity) }, token)
      navigate(`/trips/${targetTripId}?tab=details`, {
        replace: true,
        state: { successMessage: 'The places are saved with your trip.' },
      })
    })
  }

  const sources = [...new Set((places ?? []).map((place) => place.attribution))].filter(Boolean)

  return (
    <Page
      title="Explore"
      text={
        targetTripId
          ? 'Find places to see and save them with your trip.'
          : 'Look up any town in India and see what there is to visit.'
      }
      back={targetTripId ? { to: `/trips/${targetTripId}`, label: 'Back to the trip' } : undefined}
    >
      <form onSubmit={submit} role="search" className="flex flex-col gap-3 sm:flex-row">
        <div className="relative flex-1">
          <Search
            aria-hidden
            className="pointer-events-none absolute left-4 top-1/2 size-5 -translate-y-1/2 text-slate-500"
          />
          <input
            type="search"
            required
            minLength={2}
            aria-label="Town or city"
            placeholder="Town or city"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
            className={`${inputClass} min-h-14 pl-12 text-lg`}
          />
        </div>
        <button
          type="submit"
          disabled={searching.isBusy}
          className={`${primaryButton} min-h-14 px-8 text-lg`}
        >
          {searching.isBusy ? 'Searching...' : 'Search'}
        </button>
      </form>

      <div className="mt-8 space-y-8">
        <Problem text={searching.error} onRetry={() => search(query)} />
        {searching.isBusy && <Loading cards={3} columns />}

        {!towns && !searching.isBusy && !searching.error && (
          <section>
            <h2 className="text-xl font-semibold">Popular places</h2>
            <div className="mt-4 grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
              {DESTINATIONS.map((destination) => (
                <DestinationCard
                  key={destination.id}
                  destination={destination}
                  onChoose={() => search(destination.name)}
                />
              ))}
            </div>
          </section>
        )}

        {towns?.length === 0 && (
          <EmptyState
            icon={Compass}
            title={`We did not find "${query.trim()}"`}
            text="Check the spelling, or try the name of a larger town nearby."
          />
        )}

        {towns && towns.length > 1 && (
          <section>
            <h2 className="text-xl font-semibold">Which one do you mean?</h2>
            <div className="mt-4 grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
              {towns.map((item) => (
                <button
                  key={item.placeId}
                  type="button"
                  aria-pressed={town?.placeId === item.placeId}
                  onClick={() => open(item)}
                  className={`flex items-start gap-3 rounded-2xl border bg-white p-4 text-left transition hover:border-brand-600 ${
                    town?.placeId === item.placeId
                      ? 'border-brand-700 bg-brand-50'
                      : 'border-slate-200'
                  }`}
                >
                  <MapPin aria-hidden className="mt-0.5 size-5 shrink-0 text-accent-700" />
                  <span className="min-w-0">
                    <span className="block font-semibold text-slate-900">{townName(item)}</span>
                    <span className="block text-sm text-slate-600">{townArea(item)}</span>
                  </span>
                </button>
              ))}
            </div>
          </section>
        )}

        {town && (
          <section aria-live="polite" className="space-y-5">
            <div className="flex flex-wrap items-baseline justify-between gap-3">
              <h2 className="text-2xl font-bold tracking-tight">What to see in {townName(town)}</h2>
              {places && places.length > 0 && (
                <p className="text-slate-600">
                  {places.length} {places.length === 1 ? 'place' : 'places'}
                </p>
              )}
            </div>
            <Problem text={loading.error} onRetry={() => open(town)} />
            {loading.isBusy && !places && <Loading cards={6} columns />}

            {places?.length === 0 && (
              <EmptyState
                icon={MapPin}
                title="No sights found here"
                text="Our maps do not list any for this place yet. A larger town nearby may have some."
              />
            )}

            {places && places.length > 0 && (
              <>
                <div ref={map} className="scroll-mt-24">
                  <DestinationMap places={places} selectedPlaceId={onMap} onSelectPlace={setOnMap} />
                </div>
                <ul className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
                  {places.map((place) => (
                    <PlaceCard
                      key={place.placeId}
                      place={place}
                      photo={photos?.[place.placeId]}
                      isLoadingPhotos={photos === null}
                      isChosen={chosen.includes(place.placeId)}
                      isOnMap={onMap === place.placeId}
                      onToggle={() =>
                        setChosen((old) =>
                          old.includes(place.placeId)
                            ? old.filter((id) => id !== place.placeId)
                            : [...old, place.placeId],
                        )
                      }
                      onShow={() => {
                        setOnMap(place.placeId)
                        map.current?.scrollIntoView()
                      }}
                    />
                  ))}
                </ul>
                {sources.length > 0 && (
                  <p className="text-sm text-slate-600">Source: {sources.join(', ')}</p>
                )}
              </>
            )}
          </section>
        )}
      </div>

      {chosen.length > 0 && (
        <div className="sticky bottom-20 z-30 mt-6 rounded-2xl bg-brand-900 p-4 text-white shadow-xl md:bottom-6">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <p role="status" className="text-lg font-semibold">
              {chosen.length} {chosen.length === 1 ? 'place' : 'places'} chosen
            </p>
            <button
              type="button"
              onClick={use}
              disabled={adding.isBusy}
              className="inline-flex min-h-11 items-center rounded-xl bg-accent-400 px-5 py-2 font-semibold text-brand-950 hover:bg-accent-300 disabled:opacity-60"
            >
              {targetTripId
                ? adding.isBusy
                  ? 'Saving...'
                  : 'Save with my trip'
                : 'Make a trip with these'}
            </button>
          </div>
          {adding.error && (
            <div className="mt-3">
              <Problem text={adding.error} />
            </div>
          )}
        </div>
      )}
    </Page>
  )
}

export default DestinationsPage
