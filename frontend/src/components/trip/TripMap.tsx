import { divIcon, Browser, type Marker as LeafletMarker } from 'leaflet'
import { useEffect, useMemo, useRef } from 'react'
import { MapContainer, Marker, Polyline, Popup, TileLayer, useMap } from 'react-leaflet'
import 'leaflet/dist/leaflet.css'

import { directionsTo, type MapPoint, type MapView } from '../../lib/tripDays'

const MARKER =
  'flex! items-center justify-center rounded-full border-2 border-white text-base font-bold text-white shadow-md'

const BED =
  '<svg aria-hidden="true" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M2 20v-8a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2v8"/><path d="M4 10V6a2 2 0 0 1 2-2h12a2 2 0 0 1 2 2v4"/><path d="M12 4v6"/><path d="M2 18h20"/></svg>'

function iconOf(number: number | null) {
  return divIcon({
    html: number === null ? BED : String(number),
    className: `${MARKER} ${number === null ? 'bg-indigo-700' : 'bg-accent-700'}`,
    iconSize: [32, 32],
    popupAnchor: [0, -14],
  })
}

function FitToPoints({ points }: { points: MapPoint[] }) {
  const map = useMap()

  useEffect(() => {
    map.fitBounds(
      points.map((point) => [point.latitude, point.longitude]),
      { padding: [32, 32], maxZoom: 14 },
    )
  }, [map, points])

  // The map does not notice by itself that there is more or less space for it.
  useEffect(() => {
    const observer = new ResizeObserver(() => map.invalidateSize())
    observer.observe(map.getContainer())
    return () => observer.disconnect()
  }, [map])

  return null
}

interface PlaceMarkerProps {
  point: MapPoint
  isWholeTrip: boolean
  /** A new object each time somebody asks to see this place. */
  asked: object | null
}

function PlaceMarker({ point, isWholeTrip, asked }: PlaceMarkerProps) {
  const marker = useRef<LeafletMarker>(null)
  const icon = useMemo(() => iconOf(point.number), [point.number])

  useEffect(() => {
    if (asked) marker.current?.openPopup()
  }, [asked])

  return (
    <Marker
      ref={marker}
      position={[point.latitude, point.longitude]}
      icon={icon}
      title={point.name}
    >
      <Popup>
        <span className="block text-base font-semibold">{point.name}</span>
        {isWholeTrip && point.number !== null && (
          <span className="block text-sm text-slate-600">Day {point.number}</span>
        )}
        <a
          href={directionsTo(point)}
          target="_blank"
          rel="noopener noreferrer"
          className="mt-1 inline-block text-sm font-semibold"
        >
          Directions in Google Maps
        </a>
      </Popup>
    </Marker>
  )
}

interface TripMapProps {
  view: MapView
  /** The stop somebody wants to see on the map */
  asked: { key: string } | null
}

/** The stops of one day in their order, or the sights of the whole trip. */
function TripMap({ view: { points, isWholeTrip }, asked }: TripMapProps) {
  if (points.length === 0) return null

  return (
    <figure>
      <MapContainer
        center={[points[0].latitude, points[0].longitude]}
        zoom={12}
        scrollWheelZoom={false}
        // One finger scrolls the page, two fingers move the map.
        dragging={!Browser.mobile}
        className="isolate z-0 h-60 w-full rounded-2xl border border-slate-200 sm:h-72"
      >
        <TileLayer
          attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
          url="https://tile.openstreetmap.org/{z}/{x}/{y}.png"
        />
        <FitToPoints points={points} />
        {!isWholeTrip && points.length > 1 && (
          <Polyline
            positions={points.map((point) => [point.latitude, point.longitude])}
            pathOptions={{ color: '#07575f', weight: 3, dashArray: '2 8' }}
          />
        )}
        {points.map((point) => (
          <PlaceMarker
            key={point.key}
            point={point}
            isWholeTrip={isWholeTrip}
            asked={asked?.key === point.key ? asked : null}
          />
        ))}
      </MapContainer>
      <figcaption className="mt-2 text-sm text-slate-600">
        {isWholeTrip
          ? 'The numbers are the days of your trip.'
          : 'The numbers are the stops of this day, in order.'}
      </figcaption>
    </figure>
  )
}

export default TripMap
