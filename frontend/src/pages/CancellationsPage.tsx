import { Link } from 'react-router-dom'

import { PolicyPage } from '../components/policy/PolicyPage'
import { textButton } from '../components/ui/basics'

const TRAIN_CHARGES = [
  [
    'More than 72 hours before it leaves',
    'A fixed charge: ₹120 in Sleeper, ₹180 in AC 3 Tier and Chair Car, ₹200 in AC 2 Tier, ₹240 in AC First Class. In AC, 5% GST comes on top.',
  ],
  ['72 to 24 hours before', 'A quarter of the fare, but at least the fixed charge'],
  ['24 to 8 hours before', 'Half of the fare, but at least the fixed charge'],
  ['Less than 8 hours before', 'Everything'],
]

function CancellationsPage() {
  return (
    <PolicyPage
      title="Cancelling and refunds"
      text="You pay nothing to TripPilot, so refunds come from where you booked."
      changedOn="31 December 2026"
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
              <li>
                Then open &quot;Do you have to cancel?&quot; under the booking here, and type what you get back. We stop
                reminding you, and only what you lost stays in the costs of your group.
              </li>
            </ul>
          ),
        },
        {
          id: 'kinds',
          title: 'What to look out for',
          body: (
            <ul>
              <li>
                <strong>Trains:</strong> see the table below. If the railway cancels the train, or it leaves more than
                3 hours late and you do not travel, you get everything back. For the late train, file a &quot;TDR&quot;
                on IRCTC before it leaves. The railway helpline is 139.
              </li>
              <li>
                <strong>Flights:</strong> cheap fares often give back only the taxes and airport fees, but those always
                come back. In the first 48 hours after booking on the airline&apos;s own website, cancelling is free if
                the flight is at least 7 days away. If the airline cancels, you can usually choose another flight or
                your money.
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
          id: 'trains',
          title: 'Trains: what you lose',
          body: (
            <>
              <p>For a confirmed ticket, for each traveller. The railway made these rules stricter in April 2026.</p>
              <div className="overflow-x-auto">
                <table className="w-full text-left">
                  <thead>
                    <tr className="border-b border-slate-300">
                      <th className="py-2 pr-4">You cancel</th>
                      <th className="py-2">You lose</th>
                    </tr>
                  </thead>
                  <tbody className="align-top">
                    {TRAIN_CHARGES.map(([time, charge]) => (
                      <tr key={time} className="border-b border-slate-200">
                        <td className="py-2 pr-4">{time}</td>
                        <td className="py-2">{charge}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
              <ul>
                <li>
                  <strong>Tatkal:</strong> a confirmed Tatkal ticket gives nothing back.
                </li>
                <li>
                  <strong>RAC and waiting list:</strong> about ₹60 for each traveller, until 30 minutes before the
                  train leaves. If an online ticket is still on the waiting list when the final list is made, it is
                  cancelled by itself and the money comes back.
                </li>
                <li>The fee for booking online never comes back.</li>
              </ul>
              <p>
                We read these rules in December 2026 in travel guides, not in a paper of the railway. IRCTC shows the
                exact sum before you confirm, and only that counts.
              </p>
            </>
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
                  className={`${textButton} wrap-anywhere`}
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
