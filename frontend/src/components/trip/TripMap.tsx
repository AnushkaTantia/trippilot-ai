import { useEffect } from 'react'
import { CircleMarker, MapContainer, Popup, TileLayer, useMap } from 'react-leaflet'
import 'leaflet/dist/leaflet.css'

export interface MapPoint {
  name: string
  type: string
  latitude: number
  longitude: number
}

const COLORS: Record<string, string> = { STAY: '#0f172a', MEAL: '#ea580c' }

function FitToPoints({ points }: { points: MapPoint[] }) {
  const map = useMap()

  useEffect(() => {
    map.fitBounds(
      points.map((point) => [point.latitude, point.longitude]),
      { padding: [30, 30], maxZoom: 14 },
    )
  }, [map, points])

  return null
}

function TripMap({ points }: { points: MapPoint[] }) {
  if (points.length === 0) return null

  return (
    <MapContainer
      center={[points[0].latitude, points[0].longitude]}
      zoom={12}
      scrollWheelZoom={false}
      className="z-0 h-72 w-full rounded-2xl border border-slate-200"
    >
      <TileLayer
        attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
        url="https://tile.openstreetmap.org/{z}/{x}/{y}.png"
      />
      <FitToPoints points={points} />
      {points.map((point) => (
        <CircleMarker
          key={`${point.type}-${point.name}`}
          center={[point.latitude, point.longitude]}
          radius={9}
          pathOptions={{
            color: '#fff',
            weight: 2,
            fillColor: COLORS[point.type] ?? '#0284c7',
            fillOpacity: 1,
          }}
        >
          <Popup>{point.name}</Popup>
        </CircleMarker>
      ))}
    </MapContainer>
  )
}

export default TripMap
