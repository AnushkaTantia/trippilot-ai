
import { Link } from 'react-router-dom'

function LandingPage() {
  return (
    <main className="flex min-h-screen items-center justify-center bg-slate-950 px-6">
      <div className="max-w-2xl text-center">
        <p className="mb-5 text-sm font-semibold uppercase tracking-[0.3em] text-sky-400">
          Your journey starts here
        </p>

        <h1 className="text-5xl font-bold tracking-tight text-white sm:text-7xl">
          Explore more.
          <br />
          <span className="text-sky-400">Travel smarter.</span>
        </h1>

        <p className="mx-auto mt-6 max-w-xl text-lg leading-8 text-slate-300">
          Say where you want to go, or just what you feel like. TripPilot plans
          the whole journey from your front door and back, keeps it within your
          budget, and shows you where to book each part.
        </p>

        <div className="mt-9 flex flex-wrap justify-center gap-4">
          <Link
            to="/plan"
            className="rounded-lg bg-sky-500 px-7 py-3 font-semibold text-white transition hover:bg-sky-400"
          >
            Start planning
          </Link>

          <Link
            to="/destinations"
            className="rounded-lg border border-slate-600 px-7 py-3 font-semibold text-white transition hover:bg-slate-800"
          >
            Explore destinations
          </Link>
        </div>
      </div>
    </main>
  )
}

export default LandingPage
