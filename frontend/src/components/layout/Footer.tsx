import { Link } from 'react-router-dom'

import { Logo } from '../ui/Logo'
import { EXPLORE, PLAN, TRIPS } from './navigation'

const external = 'underline decoration-brand-500 underline-offset-4 hover:text-white'

function Footer() {
  return (
    <footer className="bg-brand-950 text-brand-100">
      <div className="mx-auto grid max-w-6xl gap-8 px-4 py-12 sm:px-6 md:grid-cols-[2fr_1fr_2fr]">
        <div>
          <span className="text-white">
            <Logo />
          </span>
          <p className="mt-4 max-w-sm">
            Plans your whole trip in India, from your front door and back.
          </p>
        </div>
        <nav aria-label="Footer">
          <ul className="space-y-2.5">
            {[PLAN, TRIPS, EXPLORE].map(({ label, path }) => (
              <li key={path}>
                <Link to={path} className="hover:text-white hover:underline">
                  {label}
                </Link>
              </li>
            ))}
            <li>
              <Link to="/credits" className="hover:text-white hover:underline">
                Photo credits
              </Link>
            </li>
          </ul>
        </nav>
        <div className="space-y-3 text-sm">
          <p>
            Times and prices in a plan are estimates. You book and pay on each company&apos;s
            own website.
          </p>
          <p>
            Maps and places from{' '}
            <a
              href="https://www.openstreetmap.org/copyright"
              target="_blank"
              rel="noopener noreferrer"
              className={external}
            >
              OpenStreetMap contributors
            </a>
            , weather from{' '}
            <a
              href="https://open-meteo.com/"
              target="_blank"
              rel="noopener noreferrer"
              className={external}
            >
              Open-Meteo
            </a>
            .
          </p>
        </div>
      </div>
    </footer>
  )
}

export default Footer
