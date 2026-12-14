
import { useEffect, useMemo } from 'react'
import {
  CircleMarker,
  MapContainer,
  Popup,
  TileLayer,
  useMap,
} from 'react-leaflet'
import type { LatLngBoundsExpression } from 'leaflet'

import 'leaflet/dist/leaflet.css'

import type { PlaceSearchResult } from '../../types/destination'

interface DestinationMapProps {
  places: PlaceSearchResult[]
  selectedPlaceId: string | null
  onSelectPlace: (placeId: string) => void
}

interface MapPoint {
  place: PlaceSearchResult
  latitude: number
  longitude: number
}

function MapViewport({
  points,
  selectedPlaceId,
}: {
  points: MapPoint[]
  selectedPlaceId: string | null
}) {
  const map = useMap()

  // Fit all attractions when the available points change.
  useEffect(() => {
    if (points.length === 0) return

    const bounds: LatLngBoundsExpression = points.map(
      ({ latitude, longitude }) => [latitude, longitude],
    )

    map.fitBounds(bounds, {
      padding: [40, 40],
      maxZoom: 14,
    })
  }, [map, points])

  // Focus smoothly on the selected attraction.
  useEffect(() => {
    if (!selectedPlaceId) return

    const selectedPoint = points.find(
      ({ place }) => place.placeId === selectedPlaceId,
    )

    if (!selectedPoint) return

    map.flyTo(
      [selectedPoint.latitude, selectedPoint.longitude],
      Math.max(map.getZoom(), 15),
      {
        animate: true,
        duration: 0.8,
      },
    )
  }, [map, points, selectedPlaceId])

  return null
}

function DestinationMap({
  places,
  selectedPlaceId,
  onSelectPlace,
}: DestinationMapProps) {
  const points = useMemo(
    () =>
      places
        .filter(
          (place) =>
            place.latitude !== null &&
            place.longitude !== null &&
            Number.isFinite(place.latitude) &&
            Number.isFinite(place.longitude) &&
            place.latitude >= -90 &&
            place.latitude <= 90 &&
            place.longitude >= -180 &&
            place.longitude <= 180,
        )
        .map((place) => ({
          place,
          latitude: place.latitude as number,
          longitude: place.longitude as number,
        })),
    [places],
  )

  if (points.length === 0) {
    return (
      <div className="flex h-[420px] items-center justify-center rounded-2xl border border-slate-200 bg-slate-100 p-6 text-center">
        <div>
          <p className="font-semibold text-slate-700">
            Map unavailable
          </p>
          <p className="mt-2 text-sm text-slate-500">
            No attractions with valid geographic coordinates are available.
          </p>
        </div>
      </div>
    )
  }

  const initialCenter: [number, number] = [
    points[0].latitude,
    points[0].longitude,
  ]

  return (
    <div className="h-[420px] overflow-hidden rounded-2xl border border-slate-200 shadow-sm">
      <MapContainer
        center={initialCenter}
        zoom={12}
        scrollWheelZoom
        className="h-full w-full"
      >
        <TileLayer
          attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
          url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
        />

        <MapViewport
          points={points}
          selectedPlaceId={selectedPlaceId}
        />

        {points.map(({ place, latitude, longitude }) => {
          const isSelected = place.placeId === selectedPlaceId

          return (
            <CircleMarker
              key={place.placeId}
              center={[latitude, longitude]}
              radius={isSelected ? 10 : 7}
              pathOptions={{
                color: isSelected ? '#0c4a6e' : '#ffffff',
                fillColor: isSelected ? '#0284c7' : '#0ea5e9',
                fillOpacity: 1,
                weight: isSelected ? 4 : 2,
              }}
              eventHandlers={{
                click: () => onSelectPlace(place.placeId),
              }}
            >
              <Popup>
                <div className="min-w-40">
                  <p className="font-semibold">
                    {place.name ||
                      place.formattedAddress?.split(',')[0] ||
                      'Unnamed location'}
                  </p>

                  {place.formattedAddress && (
                    <p className="mt-1 text-xs text-slate-600">
                      {place.formattedAddress}
                    </p>
                  )}
                </div>
              </Popup>
            </CircleMarker>
          )
        })}
      </MapContainer>
    </div>
  )
}

export default DestinationMap
