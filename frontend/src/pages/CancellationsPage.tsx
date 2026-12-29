import { Link } from 'react-router-dom'

import { PolicyPage } from '../components/policy/PolicyPage'
import { textButton } from '../components/ui/basics'

function CancellationsPage() {
  return (
    <PolicyPage
      title="Cancelling and refunds"
      text="You pay nothing to TripPilot, so refunds come from where you booked."
      changedOn="29 December 2026"
      short={
        <ul>
          <li>Cancel on the website or app where you paid. Deleting a trip here cancels nothing there.</li>
          <li>The earlier you cancel, the more you usually get back.</li>
          <li>The money goes back to the card or account with which you paid.</li>
        </ul>
      }
      sections={[
        {
          id: 'steps',
          title: 'How to cancel',
          body: (
            <ul>
              <li>
                Open the Booking tab of{' '}
                <Link to="/trips" className={textButton}>
                  your trip
                </Link>
                . If you noted your booking numbers there, you have them at hand.
              </li>
              <li>Sign in where you booked, and look for your bookings or trips.</li>
              <li>Read what you get back before you confirm.</li>
              <li>Keep the message about the cancellation until the money is there.</li>
              <li>Remove the tick from the booking here, so that we stop reminding you.</li>
            </ul>
          ),
        },
        {
          id: 'kinds',
          title: 'What to look out for',
          body: (
            <ul>
              <li>
                <strong>Trains:</strong> the refund depends on the class, on how long before the departure you
                cancel, and on whether your seat is confirmed. If the train is cancelled or very late, special
                rules apply. The railway helpline is 139.
              </li>
              <li>
                <strong>Flights:</strong> cheap fares often give back only taxes. If the airline cancels, you can
                usually choose another flight or your money.
              </li>
              <li>
                <strong>Buses:</strong> every bus company has its own table. You see it before you pay.
              </li>
              <li>
                <strong>Hotels:</strong> look for &quot;free cancellation until&quot; and note the day. Rooms
                without it are often lost when you cancel.
              </li>
              <li>
                <strong>Cabs:</strong> cancelling is usually free until a driver is on the way.
              </li>
            </ul>
          ),
        },
        {
          id: 'trouble',
          title: 'When the money does not come',
          body: (
            <ul>
              <li>Write to the company where you booked, with the booking number, and keep the answer.</li>
              <li>If that does not help, ask for the grievance officer. Every booking website in India needs one.</li>
              <li>
                Then call the National Consumer Helpline, 1915, or use{' '}
                <a
                  href="https://consumerhelpline.gov.in/"
                  target="_blank"
                  rel="noopener noreferrer"
                  className={textButton}
                >
                  consumerhelpline.gov.in
                </a>
                . It is a free service of the government.
              </li>
            </ul>
          ),
        },
        {
          id: 'trippilot',
          title: 'What we do',
          body: (
            <p>
              TripPilot is free and never asks for a card number. If somebody asks you for money in our name, do
              not pay, and{' '}
              <Link to="/contact?topic=PROBLEM" className={textButton}>
                tell us
              </Link>
              .
            </p>
          ),
        },
      ]}
    />
  )
}

export default CancellationsPage
