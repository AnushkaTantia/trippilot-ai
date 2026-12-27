import { House, IndianRupee, Route, Ticket, Users } from 'lucide-react'
import { Link } from 'react-router-dom'

import { TypeIcon } from '../components/trip/icons'
import { accentButton } from '../components/ui/basics'
import { usePageTitle } from '../hooks/usePageTitle'

const EXAMPLE = [
  ['05:10', 'CAB', 'Cab from your home to the station'],
  ['06:00', 'TRAIN', 'Rourkela to Puri by train'],
  ['12:00', 'HOTEL', 'Check in near the beach'],
  ['17:00', 'VISIT', 'Golden Beach at sunset'],
  ['20:00', 'MEAL', 'Dinner close to your hotel'],
]

const REASONS = [
  {
    icon: Route,
    title: 'Every step, not just the ticket',
    text: 'Cabs, trains or flights, hotel, sights and meals, in one timetable that fits together.',
  },
  {
    icon: IndianRupee,
    title: 'Within your budget',
    text: 'You say what you can spend. You see what each part of the trip is likely to cost.',
  },
  {
    icon: Ticket,
    title: 'Book on the real sites',
    text: 'Links to IRCTC, airlines and hotels, and one place for your booking numbers.',
  },
  {
    icon: Users,
    title: 'Good for groups',
    text: 'Invite family and friends, vote on places, and see who owes whom.',
  },
]

function LandingPage() {
  usePageTitle('Plan your whole trip in India')

  return (
    <>
      <section className="bg-brand-900 text-white">
        <div className="mx-auto grid max-w-6xl items-center gap-12 px-4 py-14 sm:px-6 lg:grid-cols-[1.1fr_1fr] lg:py-24">
          <div>
            <h1 className="text-5xl font-bold leading-[1.05] tracking-tight sm:text-6xl">
              Your whole trip, from your front door and back
            </h1>
            <p className="mt-6 max-w-xl text-xl leading-relaxed text-brand-100">
              Say where you start and where you want to go. TripPilot plans the way there, the
              stay, the sights and the way home, anywhere in India.
            </p>
            <div className="mt-9 flex flex-wrap items-center gap-4">
              <Link to="/plan" className={`${accentButton} min-h-14 px-8 text-lg`}>
                Plan a trip
              </Link>
              <Link
                to="/destinations"
                className="rounded px-2 py-3 text-lg font-semibold underline decoration-brand-400 decoration-2 underline-offset-8 hover:decoration-accent-400"
              >
                Explore places
              </Link>
            </div>
          </div>

          <figure className="rounded-3xl bg-white p-6 text-slate-900 shadow-2xl sm:p-8">
            <figcaption className="flex items-baseline justify-between gap-3 border-b border-dashed border-slate-300 pb-5">
              <span className="text-xl font-semibold">Rourkela to Puri</span>
              <span className="text-sm text-slate-600">Example, first day</span>
            </figcaption>
            <ol className="relative mt-6 space-y-5 before:absolute before:bottom-4 before:left-[4.6rem] before:top-4 before:w-0.5 before:bg-slate-200">
              {EXAMPLE.map(([time, type, title]) => (
                <li key={time} className="relative flex items-center gap-3">
                  <span className="w-11 shrink-0 tabular-nums text-slate-600">{time}</span>
                  <span className="rounded-full ring-4 ring-white">
                    <TypeIcon type={type} />
                  </span>
                  <span className="font-medium">{title}</span>
                </li>
              ))}
              <li className="relative flex items-center gap-3">
                <span className="w-11 shrink-0 text-slate-600">Day 5</span>
                <span className="flex size-9 shrink-0 items-center justify-center rounded-full bg-brand-700 text-white ring-4 ring-white">
                  <House aria-hidden className="size-4.5" />
                </span>
                <span className="font-medium">Back at your door</span>
              </li>
            </ol>
          </figure>
        </div>
      </section>

      <section className="mx-auto max-w-6xl px-4 py-16 sm:px-6 lg:py-20">
        <h2 className="max-w-xl text-3xl font-bold tracking-tight sm:text-4xl">
          One plan for everything on the way
        </h2>
        <ul className="mt-10 grid gap-x-12 gap-y-10 sm:grid-cols-2">
          {REASONS.map(({ icon: Icon, title, text }) => (
            <li key={title} className="flex gap-4">
              <Icon aria-hidden className="mt-1 size-7 shrink-0 text-brand-600" strokeWidth={1.75} />
              <div>
                <h3 className="text-xl font-semibold">{title}</h3>
                <p className="mt-1.5 text-lg text-slate-600">{text}</p>
              </div>
            </li>
          ))}
        </ul>
      </section>
    </>
  )
}

export default LandingPage
