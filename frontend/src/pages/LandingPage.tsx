import { House } from 'lucide-react'
import { Link } from 'react-router-dom'

import Ideas from '../components/destinations/Ideas'
import TripSearch from '../components/planning/TripSearch'
import { TypeIcon } from '../components/trip/icons'
import { primaryButton } from '../components/ui/basics'
import { usePageTitle } from '../hooks/usePageTitle'
import { photoFile } from '../lib/destinations'

const EXAMPLE = [
  ['05:10', 'CAB', 'Cab from your home to the station'],
  ['06:00', 'TRAIN', 'Rourkela to Puri by train'],
  ['12:55', 'CAB', 'Cab to your hotel'],
  ['13:00', 'HOTEL', 'Check in near the beach'],
  ['17:00', 'VISIT', 'Puri Beach at sunset'],
  ['20:00', 'MEAL', 'Dinner close to your hotel'],
]

const STEPS = [
  {
    title: 'Say where and when',
    text: 'Your town, where you want to go, your dates and what you can spend. A village is fine too.',
  },
  {
    title: 'Get the whole plan',
    text: 'Trains, buses, flights or cabs, hotel, sights and meals in one timetable, with what each part is likely to cost. Change it until you like it.',
  },
  {
    title: 'Book on the real websites',
    text: 'TripPilot opens the right websites for trains, buses, flights and hotels, and keeps all your booking numbers in one place.',
  },
  {
    title: 'Go together',
    text: 'Invite family and friends, vote on what to see, and share the costs fairly.',
  },
]

function LandingPage() {
  usePageTitle('Plan your whole trip in India')

  return (
    <>
      <section className="relative isolate bg-brand-900 text-white">
        <img
          src={photoFile('munnar', 1280)}
          srcSet={[640, 1280, 1920].map((width) => `${photoFile('munnar', width)} ${width}w`).join(', ')}
          sizes="100vw"
          alt=""
          fetchPriority="high"
          className="absolute inset-0 -z-20 size-full object-cover"
        />
        <div className="absolute inset-0 -z-10 bg-linear-to-r from-brand-950/90 via-brand-950/60 to-brand-950/20" />
        <div className="mx-auto max-w-6xl px-4 pb-10 pt-14 sm:px-6 sm:pb-14 lg:pt-24">
          <h1 className="max-w-3xl text-5xl font-bold leading-[1.05] tracking-tight sm:text-6xl">
            Your whole trip, from your front door and back
          </h1>
          <p className="mb-9 mt-5 max-w-xl text-xl leading-relaxed">
            The way there, the stay, the sights and the way home, anywhere in India.
          </p>
          <TripSearch />
        </div>
      </section>

      <div className="mx-auto max-w-6xl px-4 py-14 sm:px-6 lg:py-20">
        <Ideas
          title="Where would you like to go?"
          text="Choose a month or what you enjoy. Tap a place to plan a trip there."
        />
      </div>

      <section className="border-y border-slate-200 bg-white">
        <div className="mx-auto grid max-w-6xl grid-cols-1 items-center gap-12 px-4 py-14 sm:px-6 lg:grid-cols-2 lg:gap-16 lg:py-20">
          <div>
            <h2 className="text-3xl font-bold tracking-tight sm:text-4xl">How it works</h2>
            <ol className="mt-8 space-y-7">
              {STEPS.map(({ title, text }, index) => (
                <li key={title} className="flex gap-4">
                  <span
                    aria-hidden
                    className="flex size-10 shrink-0 items-center justify-center rounded-full bg-brand-700 text-lg font-bold text-white"
                  >
                    {index + 1}
                  </span>
                  <div className="pt-1">
                    <h3 className="text-xl font-semibold">{title}</h3>
                    <p className="mt-1 text-lg text-slate-600">{text}</p>
                  </div>
                </li>
              ))}
            </ol>
            <Link to="/plan" className={`${primaryButton} mt-9 min-h-14 px-8 text-lg`}>
              Plan a trip
            </Link>
          </div>

          <figure className="rounded-3xl border border-slate-200 bg-slate-50 p-6 sm:p-8">
            <figcaption className="flex flex-wrap items-baseline justify-between gap-x-3 border-b border-dashed border-slate-300 pb-5">
              <span className="text-xl font-semibold">Rourkela to Puri</span>
              <span className="text-sm text-slate-600">Example, first day</span>
            </figcaption>
            <ol className="relative mt-6 space-y-5 before:absolute before:bottom-4 before:left-[4.6rem] before:top-4 before:w-0.5 before:bg-slate-200">
              {EXAMPLE.map(([time, type, title]) => (
                <li key={time} className="relative flex items-center gap-3">
                  <span className="w-11 shrink-0 tabular-nums text-slate-600">{time}</span>
                  <span className="rounded-full ring-4 ring-slate-50">
                    <TypeIcon type={type} />
                  </span>
                  <span className="font-medium">{title}</span>
                </li>
              ))}
              <li className="relative flex items-center gap-3">
                <span className="w-11 shrink-0 text-slate-600">Day 5</span>
                <span className="flex size-9 shrink-0 items-center justify-center rounded-full bg-brand-700 text-white ring-4 ring-slate-50">
                  <House aria-hidden className="size-4.5" />
                </span>
                <span className="font-medium">Back at your door</span>
              </li>
            </ol>
          </figure>
        </div>
      </section>
    </>
  )
}

export default LandingPage
