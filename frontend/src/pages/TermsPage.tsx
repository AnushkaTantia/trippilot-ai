import { Link } from 'react-router-dom'

import { OperatorDetails, PolicyPage } from '../components/policy/PolicyPage'
import { textButton } from '../components/ui/basics'

/** See lib/policies.ts before changing what people agree to. */
function TermsPage() {
  return (
    <PolicyPage
      title="Terms of use"
      text="What you can expect from TripPilot, and what we expect from you."
      changedOn="29 December 2026"
      short={
        <ul>
          <li>TripPilot plans trips. It is free, and it sells no tickets and no rooms.</li>
          <li>Times and prices are estimates. What counts is what you see where you book.</li>
          <li>Please treat other people, and this website, with respect.</li>
        </ul>
      }
      sections={[
        {
          id: 'what',
          title: 'What TripPilot does',
          body: (
            <p>
              TripPilot makes a plan for your whole trip in India: trains, buses, flights, cabs, hotels, sights
              and costs. You book on the websites of other companies. We link to them, but we are not one of
              them, and we do not take your money.
            </p>
          ),
        },
        {
          id: 'estimates',
          title: 'Plans are estimates',
          body: (
            <>
              <p>
                Times, prices, opening hours, entry fees and the weather can change, and our sources can be
                wrong. The AI can make mistakes too. Before you pay or leave home, please check:
              </p>
              <ul>
                <li>times and prices, on the website where you book,</li>
                <li>trains: whether yours still runs at this time and on your day,</li>
                <li>opening hours and fees, at the sight itself,</li>
                <li>warnings about the weather and safety, with the authorities,</li>
                <li>allergies and wheelchair access, directly with the hotel or restaurant.</li>
              </ul>
            </>
          ),
        },
        {
          id: 'bookings',
          title: 'Your bookings',
          body: (
            <p>
              When you book, your contract is with the railway, airline, bus company or hotel, or with the
              website where you pay. Their rules apply to changes, cancellations and refunds. See{' '}
              <Link to="/cancellations" className={textButton}>
                Cancelling and refunds
              </Link>
              .
            </p>
          ),
        },
        {
          id: 'account',
          title: 'Your account',
          body: (
            <ul>
              <li>You must be 18 years or older. You can plan for children and for others.</li>
              <li>Please use your own email address, and keep your password to yourself.</li>
              <li>
                Do you think that somebody else uses your account? Change your password in{' '}
                <Link to="/account" className={textButton}>
                  My account
                </Link>{' '}
                and write to us.
              </li>
              <li>You can delete your account at any time.</li>
            </ul>
          ),
        },
        {
          id: 'together',
          title: 'Planning together',
          body: (
            <p>
              Anybody who has your invitation link can join the trip for 7 days, so send it only to people who
              travel with you. Tell us about others only what they agree to, also when you save them as
              travellers. For a child, the parents decide.
            </p>
          ),
        },
        {
          id: 'fair',
          title: 'What is not allowed',
          body: (
            <>
              <ul>
                <li>insulting, threatening or cheating others,</li>
                <li>breaking the law with the help of TripPilot,</li>
                <li>looking at the trips of others, attacking the website or overloading it with programs.</li>
              </ul>
              <p>
                We may close accounts that do this. If we closed yours by mistake, write to us and a person
                looks at it.
              </p>
            </>
          ),
        },
        {
          id: 'responsibility',
          title: 'Who is responsible for what',
          body: (
            <>
              <p>
                We take care, but we cannot promise that TripPilot always works or that every plan is right. We
                are not responsible for what railways, airlines, hotels and other companies do or fail to do.
              </p>
              <p>
                Nothing here takes away the rights that the law gives you, such as those of a consumer.
              </p>
            </>
          ),
        },
        {
          id: 'contact',
          title: 'Contact, complaints and law',
          body: (
            <>
              <OperatorDetails />
              <p>
                You get a number at once, and an answer to a complaint within one month at the latest. The law
                of India applies.
              </p>
            </>
          ),
        },
        {
          id: 'changes',
          title: 'When these terms change',
          body: (
            <p>
              We ask you to agree again when something important changes. If you do not want to, you can download
              your data and delete your account.
            </p>
          ),
        },
      ]}
    />
  )
}

export default TermsPage
