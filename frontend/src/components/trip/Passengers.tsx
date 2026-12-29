import { genderOf, getsLowerBerth, inYears, wishesFor } from '../../lib/travellers'
import type { ToBook, TripTraveller } from '../../types/trip-details'

interface PassengersProps {
  type: ToBook['type']
  people: TripTraveller[]
  /** Then tips for booking come too late. */
  isBooked: boolean
}

/** Names and wishes for one ticket, in the words that the website uses. */
function Passengers({ type, people, isBooked }: PassengersProps) {
  if (people.length === 0) return null
  const lowerBerths = !isBooked && type === 'TRAIN' && people.some(getsLowerBerth)
  const hasWishes = !isBooked && people.some((person) => wishesFor(type, person))

  return (
    <div className="mt-4 rounded-xl bg-slate-50 p-4">
      <h4 className="font-medium text-slate-900">{type === 'HOTEL' ? 'Guests' : 'Passengers'}</h4>
      <ol className="mt-1 list-decimal space-y-1 pl-5 text-slate-700">
        {people.map((person) => (
          <li key={person.id}>
            <strong className="break-words text-slate-900">{person.name}</strong>, {genderOf(person.gender)},{' '}
            {inYears(person.age)}
            {wishesFor(type, person) && `: ${wishesFor(type, person)}`}
          </li>
        ))}
      </ol>
      {lowerBerths && (
        <p className="mt-3 text-slate-700">
          <strong>A lower berth for older people:</strong> women from 45 and men from 60 can choose the quota{' '}
          &quot;Lower berth&quot; on IRCTC, for one or two people on a ticket. Type the right age.
        </p>
      )}
      {hasWishes && (
        <p className="mt-3 text-slate-600">
          Choose these wishes on the website. They are wishes: the company does not promise them.
        </p>
      )}
    </div>
  )
}

export default Passengers
