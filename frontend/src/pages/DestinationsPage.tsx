
import { useState, type FormEvent } from 'react'
import { useNavigate, useLocation } from 'react-router-dom'
import { addTripActivities } from '../services/tripActivityService'
import type { AddTripActivitiesRequest } from '../types/tripActivity'

import { useAuth } from '../context/AuthContext'
import DestinationMap from '../components/destinations/DestinationMap'
import {
  searchDestinations,
  searchPlaces,
} from '../services/destinationService'

import type {
  DestinationSearchResult,
  PlaceSearchResult,
} from '../types/destination'

function formatDistance(distance: number | null): string {
  if (distance === null) return 'Distance unavailable'

  if (distance >= 1000) {
    return `${(distance / 1000).toFixed(1)} km`
  }

  return `${distance} m`
}

function providerOf(placeId: string) {
  if (placeId.startsWith('osm-')) return 'OPENSTREETMAP'
  return placeId.startsWith('demo-') ? 'TRIPPILOT' : 'GEOAPIFY'
}

function getPlaceTitle(place: PlaceSearchResult): string {
  return (
    place.name ||
    place.formattedAddress?.split(',')[0] ||
    'Unnamed attraction'
  )
}

interface DestinationsNavigationState {
  targetTripId?: number
}

function DestinationsPage() {
  const { token } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
const navigationState =
  location.state as DestinationsNavigationState | null

const targetTripId =
  typeof navigationState?.targetTripId === 'number' &&
  Number.isInteger(navigationState.targetTripId) &&
  navigationState.targetTripId > 0
    ? navigationState.targetTripId
    : null

  const [query, setQuery] = useState('')
  const [destinations, setDestinations] = useState<
    DestinationSearchResult[]
  >([])
  const [selectedDestination, setSelectedDestination] =
    useState<DestinationSearchResult | null>(null)
  const [places, setPlaces] = useState<PlaceSearchResult[]>([])
  const [selectedPlaceId, setSelectedPlaceId] = useState<string | null>(null)
  const [selectedPlaceIds, setSelectedPlaceIds] = useState<string[]>([])

  const [isSearching, setIsSearching] = useState(false)
  const [isLoadingPlaces, setIsLoadingPlaces] = useState(false)
  const [searchError, setSearchError] = useState<string | null>(null)
  const [placesError, setPlacesError] = useState<string | null>(null)
  const [isAddingToTrip, setIsAddingToTrip] = useState(false)
  const [addToTripError, setAddToTripError] = useState<string | null>(null)

  function handleTogglePlaceSelection(placeId: string) {
  setSelectedPlaceIds((current) =>
    current.includes(placeId)
      ? current.filter((id) => id !== placeId)
      : [...current, placeId],
  )
}

function handleContinueToCreateTrip() {
  const selectedPlaces = places.filter((place) =>
    selectedPlaceIds.includes(place.placeId),
  )

  if (selectedPlaces.length === 0) return

  navigate('/trips/new', {
    state: {
      selectedPlaces,
    },
  })
}

async function handleAddToExistingTrip() {
  if (!targetTripId || !token) {
    setAddToTripError('Your trip or login session is unavailable.')
    return
  }

  const selectedPlaces = places.filter((place) =>
    selectedPlaceIds.includes(place.placeId),
  )

  if (selectedPlaces.length === 0) return

  const request: AddTripActivitiesRequest = {
    activities: selectedPlaces.map((place) => ({
      provider: providerOf(place.placeId),
      providerPlaceId: place.placeId,
      name: getPlaceTitle(place),
      formattedAddress: place.formattedAddress,
      city: place.city,
      state: place.state,
      country: place.country,
      latitude: place.latitude,
      longitude: place.longitude,
      categories: place.categories,
      sourceName: place.sourceName,
      attribution: place.attribution,
      license: place.license,
    })),
  }

  try {
    setIsAddingToTrip(true)
    setAddToTripError(null)

    const savedActivities = await addTripActivities(
      targetTripId,
      request,
      token,
    )

    navigate(`/trips/${targetTripId}`, {
      replace: true,
      state: {
        successMessage: `${savedActivities.length} attraction(s) added to your trip.`,
      },
    })
  } catch (error) {
    setAddToTripError(
      error instanceof Error
        ? error.message
        : 'Unable to add attractions to this trip. Please try again.',
    )
  } finally {
    setIsAddingToTrip(false)
  }
}

  async function handleSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()

    const trimmedQuery = query.trim()

    if (trimmedQuery.length < 2) {
      setSearchError('Enter at least 2 characters to search.')
      return
    }

    if (!token) {
      setSearchError('Your session is unavailable. Please log in again.')
      return
    }

    setIsSearching(true)
    setSearchError(null)
    setPlacesError(null)
    setDestinations([])
    setSelectedDestination(null)
    setPlaces([])
    setSelectedPlaceIds([])
    setSelectedPlaceId(null)

    try {
      const results = await searchDestinations(trimmedQuery, token)
      setDestinations(results)

      if (results.length === 0) {
        setSearchError(
          'No matching destinations found. Try another search.',
        )
      }
    } catch (error) {
      setSearchError(
        error instanceof Error
          ? error.message
          : 'Unable to search destinations. Please try again.',
      )
    } finally {
      setIsSearching(false)
    }
  }

  async function handleSelectDestination(
    destination: DestinationSearchResult,
  ) {
    if (!token) {
      setPlacesError('Your session is unavailable. Please log in again.')
      return
    }
    if (selectedDestination?.placeId !== destination.placeId) {
      setSelectedPlaceIds([])
    }

    setSelectedDestination(destination)
    setPlaces([])
    setSelectedPlaceId(null)
    setPlacesError(null)
    setIsLoadingPlaces(true)

    try {
      const results = await searchPlaces(destination.placeId, token)
      setPlaces(results)

      if (results.length === 0) {
        setPlacesError(
          'No attractions were found for this destination.',
        )
      }
    } catch (error) {
      setPlacesError(
        error instanceof Error
          ? error.message
          : 'Unable to load attractions. Please try again.',
      )
    } finally {
      setIsLoadingPlaces(false)
    }
  }

  return (
    <main className="min-h-screen bg-slate-50 px-4 py-8 sm:px-6 lg:px-10">
      <div className="mx-auto max-w-7xl space-y-8">

        {/* Page heading */}
        <section className="relative overflow-hidden rounded-3xl bg-slate-950 px-6 py-10 text-white shadow-xl sm:px-10 lg:py-14">
          <div className="absolute -right-20 -top-24 h-72 w-72 rounded-full bg-sky-500/20 blur-3xl" />
          <div className="absolute -bottom-28 left-1/3 h-64 w-64 rounded-full bg-indigo-500/20 blur-3xl" />

          <div className="relative max-w-2xl">
            <p className="mb-3 text-sm font-semibold uppercase tracking-[0.2em] text-sky-300">
              Discover somewhere new
            </p>

            <h1 className="text-3xl font-bold tracking-tight sm:text-5xl">
              Find your next
              <span className="block text-sky-300">
                unforgettable journey.
              </span>
            </h1>

            <p className="mt-5 max-w-xl text-sm leading-7 text-slate-300 sm:text-base">
              Explore destinations, discover local attractions,
              and find places worth adding to your next adventure.
            </p>
          </div>
        </section>

        {/* Search section */}
        <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm sm:p-7">
          <div className="mb-5">
            <h2 className="text-xl font-bold text-slate-900">
              Where would you like to go?
            </h2>
            <p className="mt-1 text-sm text-slate-500">
              Search for a city, town, or travel destination.
            </p>
          </div>

          <form
            onSubmit={handleSearch}
            className="flex flex-col gap-3 sm:flex-row"
          >
            <div className="flex flex-1 items-center gap-3 rounded-xl border border-slate-300 bg-slate-50 px-4 transition focus-within:border-sky-500 focus-within:ring-2 focus-within:ring-sky-100">
              <span className="text-xl text-slate-400" aria-hidden="true">
                ⌕
              </span>

              <input
                type="search"
                value={query}
                onChange={(event) => setQuery(event.target.value)}
                placeholder="Try Manali, Jaipur, Goa..."
                aria-label="Search destinations"
                className="h-12 w-full bg-transparent text-sm text-slate-900 outline-none placeholder:text-slate-400"
              />
            </div>

            <button
              type="submit"
              disabled={isSearching}
              className="rounded-xl bg-sky-600 px-7 py-3 text-sm font-semibold text-white shadow-sm transition hover:bg-sky-700 disabled:cursor-not-allowed disabled:opacity-60"
            >
              {isSearching ? 'Searching...' : 'Explore destinations'}
            </button>
          </form>

          {searchError && (
            <p
              role="alert"
              className="mt-4 rounded-lg bg-rose-50 px-4 py-3 text-sm text-rose-700"
            >
              {searchError}
            </p>
          )}
        </section>

        {/* Destination results */}
        {destinations.length > 0 && (
          <section className="space-y-4">
            <div>
              <h2 className="text-xl font-bold text-slate-900">
                Search results
              </h2>
              <p className="mt-1 text-sm text-slate-500">
                Select a destination to explore its attractions.
              </p>
            </div>

            <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
              {destinations.map((destination) => {
                const isSelected =
                  selectedDestination?.placeId === destination.placeId

                return (
                  <button
                    key={destination.placeId}
                    type="button"
                    onClick={() => handleSelectDestination(destination)}
                    disabled={isLoadingPlaces && isSelected}
                    className={`rounded-2xl border p-5 text-left transition hover:-translate-y-0.5 hover:shadow-md ${
                      isSelected
                        ? 'border-sky-500 bg-sky-50 ring-2 ring-sky-100'
                        : 'border-slate-200 bg-white hover:border-sky-300'
                    }`}
                  >
                    <div className="flex items-start justify-between gap-3">
                      <div>
                        <h3 className="font-bold text-slate-900">
                          {destination.name ||
                            destination.city ||
                            'Unnamed destination'}
                        </h3>

                        <p className="mt-1 text-sm text-slate-500">
                          {[destination.city, destination.state, destination.country]
                            .filter(Boolean)
                            .filter(
                              (value, index, values) =>
                                values.indexOf(value) === index,
                            )
                            .join(', ') || 'Location details unavailable'}
                        </p>
                      </div>

                      <span className="rounded-full bg-sky-100 px-3 py-1 text-xs font-semibold text-sky-700">
                        {isSelected ? 'Selected' : 'Explore'}
                      </span>
                    </div>

                    {destination.formattedAddress && (
                      <p className="mt-4 line-clamp-2 text-xs leading-5 text-slate-500">
                        {destination.formattedAddress}
                      </p>
                    )}

                    <p className="mt-4 text-sm font-semibold text-sky-700">
                      View attractions →
                    </p>
                  </button>
                )
              })}
            </div>
          </section>
        )}

        {/* Selected destination attractions */}
        {selectedDestination && (
          <section className="space-y-5" aria-live="polite">
            <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-end">
              <div>
                <p className="text-sm font-semibold uppercase tracking-wider text-sky-600">
                  Destination exploration
                </p>

                <h2 className="mt-1 text-2xl font-bold text-slate-900">
                  Explore {selectedDestination.name ||
                    selectedDestination.city ||
                    'your destination'}
                </h2>

                <p className="mt-1 text-sm text-slate-500">
                  {selectedDestination.formattedAddress}
                </p>
              </div>
              
              {!isLoadingPlaces && selectedPlaceIds.length > 0 && (
                <div className="flex flex-col gap-3 rounded-2xl border border-sky-200 bg-sky-50 p-5 sm:flex-row sm:items-center sm:justify-between">
                  <div>
                    <p className="font-semibold text-sky-900">
                      {selectedPlaceIds.length} attraction(s) selected
                    </p>

                    <p className="mt-1 text-sm text-sky-700">
                      {targetTripId
                      ? 'Add these attractions to your existing trip.'
                      : 'Continue to create a trip with these attractions.'}
                    </p>

                      {addToTripError && targetTripId && (
                    <p role="alert" className="mt-2 text-sm text-red-700">
                      {addToTripError}
                    </p>
                    )}
                  </div>

                  <button
                    type="button"
                    onClick={
                    targetTripId
                    ? handleAddToExistingTrip
                    : handleContinueToCreateTrip
                    }
                    disabled={isAddingToTrip}
                    className="rounded-xl bg-sky-600 px-5 py-3 text-sm font-semibold text-white transition hover:bg-sky-700 disabled:cursor-not-allowed disabled:opacity-60"
                  >
                    {targetTripId
                    ? isAddingToTrip
                    ? 'Adding attractions...'
                    : 'Add to existing trip →'
                    : 'Continue to create trip →'}
                  </button>
                </div>
              )}

              {!isLoadingPlaces && places.length > 0 && (
                <div className="flex flex-wrap items-center gap-3">
                  <span className="text-sm font-medium text-slate-500">
                    {places.length} attractions found
                  </span>

                    {selectedPlaceIds.length > 0 && (
                  <span className="rounded-full bg-sky-100 px-3 py-1 text-sm font-semibold text-sky-700">
                    {selectedPlaceIds.length} selected
                  </span>
                    )}
                </div>
            )}
            </div>

            {isLoadingPlaces && (
              <div className="rounded-2xl border border-slate-200 bg-white p-10 text-center">
                <div className="mx-auto h-8 w-8 animate-spin rounded-full border-4 border-slate-200 border-t-sky-600" />
                <p className="mt-4 text-sm font-medium text-slate-600">
                  Discovering attractions...
                </p>
              </div>
            )}

            {placesError && !isLoadingPlaces && (
              <div
                role="alert"
                className="rounded-xl bg-amber-50 p-4 text-sm text-amber-800"
              >
                {placesError}
                <button
                  type="button"
                  onClick={() => handleSelectDestination(selectedDestination)}
                  className="ml-2 font-semibold underline"
                >
                  Try again
                </button>
              </div>
            )}
            {!isLoadingPlaces && places.length > 0 && (
              <div className="space-y-3">
                <div>
                  <h3 className="text-lg font-bold text-slate-900">
                    Explore on the map
                  </h3>
                  <p className="text-sm text-slate-500">
                    Select a marker to explore an attraction.
                  </p>
                </div>

                <DestinationMap
                  places={places}
                  selectedPlaceId={selectedPlaceId}
                  onSelectPlace={setSelectedPlaceId}
                />
              </div>
            )}
            {!isLoadingPlaces && places.length > 0 && (
              <div className="grid gap-5 sm:grid-cols-2 xl:grid-cols-3">
                {places.map((place) => {
                  const isUnnamed = !place.name

                  return (
                    <article
                      key={place.placeId}
                      className={`overflow-hidden rounded-2xl border shadow-sm transition hover:-translate-y-1 hover:shadow-lg ${
                      selectedPlaceId === place.placeId
                      ? 'border-sky-500 bg-sky-50 ring-2 ring-sky-100'
                      : 'border-slate-200 bg-white'
                    }`}
                  >
                      <div className="flex h-36 items-center justify-center bg-gradient-to-br from-sky-100 via-indigo-50 to-slate-100">
                        <span className="text-5xl" aria-hidden="true">
                          {place.categories.some((category) =>
                            category.includes('viewpoint'),
                          )
                            ? '🏔️'
                            : '📍'}
                        </span>
                      </div>

                      <div className="p-5">
                        <div className="flex flex-wrap gap-2">
                          <span className="rounded-full bg-sky-50 px-2.5 py-1 text-xs font-semibold text-sky-700">
                            {isUnnamed ? 'Natural location' : 'Attraction'}
                          </span>

                          {place.distanceMeters !== null && (
                            <span className="rounded-full bg-slate-100 px-2.5 py-1 text-xs text-slate-600">
                              {formatDistance(place.distanceMeters)}
                            </span>
                          )}
                        </div>

                        <h3 className="mt-3 text-lg font-bold text-slate-900">
                          {getPlaceTitle(place)}
                        </h3>

                        <p className="mt-2 line-clamp-2 text-sm leading-6 text-slate-500">
                          {place.formattedAddress ||
                            'Address details unavailable'}
                        </p>

                        {place.categories.length > 0 && (
                          <div className="mt-4 flex flex-wrap gap-2">
                            {place.categories
                              .filter((category) => category !== 'tourism')
                              .map((category) => (
                                <span
                                  key={category}
                                  className="rounded-md bg-slate-100 px-2 py-1 text-xs text-slate-600"
                                >
                                  {category
                                    .split('.')
                                    .at(-1)
                                    ?.replaceAll('_', ' ')}
                                </span>
                              ))}
                          </div>
                        )}

                        
                        {place.latitude !== null &&
                          place.longitude !== null && (
                          <>
                          <p className="mt-4 text-xs text-slate-400">
                            {place.latitude.toFixed(5)},{' '}
                            {place.longitude.toFixed(5)}
                          </p>

                          <button
                            type="button"
                            onClick={() => setSelectedPlaceId(place.placeId)}
                            className="mt-4 text-sm font-semibold text-sky-700 transition hover:text-sky-900"
                          >
                          {selectedPlaceId === place.placeId
                          ? '✓ Selected on map'
                          : 'Show on map →'}
                          </button>
                          </>
                      )}

                      <button
                        type="button"
                        onClick={() => handleTogglePlaceSelection(place.placeId)}
                        aria-pressed={selectedPlaceIds.includes(place.placeId)}
                        className={`mt-3 w-full rounded-xl px-4 py-2.5 text-sm font-semibold transition ${
                        selectedPlaceIds.includes(place.placeId)
                        ? 'border border-sky-200 bg-sky-50 text-sky-700 hover:bg-sky-100'
                        : 'bg-slate-900 text-white hover:bg-slate-700'
                        }`}
                    >
                        {selectedPlaceIds.includes(place.placeId)
                        ? '✓ Selected for trip'
                        : '+ Add to selection'}
                    </button>

                        {place.attribution && (
                          <p className="mt-3 border-t border-slate-100 pt-3 text-xs text-slate-400">
                            {place.attribution}
                          </p>
                        )}
                      </div>
                    </article>
                  )
                })}
              </div>
            )}
          </section>
        )}

        {/* Initial state */}
        {destinations.length === 0 &&
          !isSearching &&
          !searchError &&
          !selectedDestination && (
            <section className="rounded-2xl border border-dashed border-slate-300 bg-white px-6 py-12 text-center">
              <div className="text-4xl" aria-hidden="true">
                🧭
              </div>

              <h2 className="mt-4 text-lg font-bold text-slate-900">
                Your next adventure starts here
              </h2>

              <p className="mx-auto mt-2 max-w-md text-sm leading-6 text-slate-500">
                Search for a destination to discover attractions,
                viewpoints and interesting places to explore.
              </p>
            </section>
          )}
      </div>
    </main>
  )
}

export default DestinationsPage
