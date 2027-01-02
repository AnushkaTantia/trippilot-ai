import { Link } from 'react-router-dom'

import { OperatorDetails, PolicyPage } from '../components/policy/PolicyPage'
import { textButton } from '../components/ui/basics'

/** Describes what the software does. Change it together with the software, and see lib/policies.ts. */
function PrivacyPage() {
  return (
    <PolicyPage
      title="Privacy policy"
      text="What TripPilot knows about you, why, and what you can do about it."
      changedOn="2 January 2027"
      short={
        <ul>
          <li>We use your data to plan your trips and to keep your account safe. For nothing else.</li>
          <li>We do not sell it, show no advertising and do not follow you on other websites.</li>
          <li>
            You can{' '}
            <Link to="/account" className={textButton}>
              download or delete everything
            </Link>{' '}
            yourself, at any time.
          </li>
        </ul>
      }
      sections={[
        {
          id: 'what',
          title: 'What we know about you',
          body: (
            <ul>
              <li>
                <strong>Your account:</strong> your name, your email address, and your password in a form
                that nobody can read, not even we.
              </li>
              <li>
                <strong>Your trips:</strong> from where to where, when, with how many people, your budget,
                the plan, what you booked elsewhere if you tell us, shared costs, comments and votes.
              </li>
              <li>
                <strong>What you need on the way, if you tell us:</strong> the ages of children, how many
                older people come along, whether walking is hard for somebody, food and allergies.
              </li>
              <li>
                <strong>People you travel with, if you save them:</strong> name, date of birth, gender, and which
                berth, seat and meals they like. We ask for no ID numbers and no phone numbers. If you type
                your booking number, for example the PNR of a train, we keep that too.
              </li>
              <li>
                <strong>Tickets and papers, if you add them to a trip:</strong> the files as you give them to us, with
                everything that is written on them, such as names and ages. From photos we first take out the place
                where they were taken. Please do not add pictures of ID cards or bank cards.
              </li>
              <li>
                <strong>Messages:</strong> what you write to the planner, to your group and to us.
              </li>
              <li>
                <strong>Technical details:</strong> your internet address, which we need to stop misuse and
                to find mistakes, and the kind of device on which you are signed in. When a page stops working,
                your browser tells us which page and which error it was, without your name.
              </li>
            </ul>
          ),
        },
        {
          id: 'why',
          title: 'Why we use it',
          body: (
            <>
              <ul>
                <li>To make plans that fit you, and to keep them for you.</li>
                <li>To show you names, ages and wishes when you book tickets for people whom you saved.</li>
                <li>To keep your tickets in one place, for you and the people on your trip.</li>
                <li>To let you travel together with people whom you invite.</li>
                <li>To send emails that you need: codes, reminders of your trip, answers to your questions.</li>
                <li>To keep accounts safe, and to find and repair mistakes.</li>
              </ul>
              <p>
                You agree to this when you create your account. You can take that back at any time by
                deleting your account. Without an account you can still plan a trip.
              </p>
            </>
          ),
        },
        {
          id: 'who',
          title: 'Who else sees some of it',
          body: (
            <ul>
              <li>
                <strong>The people who run TripPilot</strong> can look up your account, the list of your trips,
                payments and your messages to us, to help you or to stop misuse. They do not see your tickets, the
                people you saved, your chats or your password there. Every look is written down, and
                &quot;Download my data&quot; shows it to you.
              </li>
              <li>
                <strong>People on your trip</strong> see your name, your wishes and budget for that trip,
                your comments and votes, and the shared costs. If you have no name in your profile, they see
                your email address. When you add somebody whom you saved, they see that name, age, gender and
                wishes. Only those who can change the trip also see the date of birth. Everybody on the trip can open
                the tickets and papers that you add.
              </li>
              <li>
                <strong>Map, weather and travel information services</strong> (such as OpenStreetMap,
                Geoapify, Open-Meteo and Wikipedia) get the names and places of towns and sights from our
                servers. They do not learn who is asking.
              </li>
              <li>
                <strong>Maps and photos on your screen</strong> come straight from OpenStreetMap and
                Wikimedia. Like every website that you open, they see your internet address.
              </li>
              <li>
                <strong>The AI chat</strong> works with OpenAI. What you write there, the details of the trip
                and the wishes of your group go to OpenAI, without names from your account. If you do not want
                that, use the form: it plans without AI. Please do not write passwords, ID numbers or
                illnesses into the chat.
              </li>
              <li>
                <strong>Booking websites</strong> get nothing from us until you open a link to them. The link
                can contain the towns, the dates, how many people travel and the ages of children, but no names. Then their own rules apply.
              </li>
              <li>
                <strong>Companies that work for us</strong> run our servers and deliver our emails. They may
                use the data only for that.
              </li>
              <li>
                <strong>Authorities</strong> get data only when the law demands it.
              </li>
              <li>Some of these companies work outside India.</li>
            </ul>
          ),
        },
        {
          id: 'how-long',
          title: 'How long we keep it',
          body: (
            <ul>
              <li>
                <strong>Plans without an account:</strong> 7 days.
              </li>
              <li>
                <strong>Your account and your trips:</strong> until you delete them.
              </li>
              <li>
                <strong>People you saved:</strong> until you delete them or your account. They leave a trip
                when you leave it.
              </li>
              <li>
                <strong>Tickets and papers:</strong> until you delete them, the trip or your account, or leave the
                trip.
              </li>
              <li>
                <strong>Codes and links in emails:</strong> they stop working after 30 minutes and are
                deleted soon after.
              </li>
              <li>
                <strong>Technical records with internet addresses:</strong> until newer ones overwrite them.
              </li>
              <li>
                <strong>Messages to us:</strong> one year.
              </li>
              <li>
                <strong>After you delete your account:</strong> trips that you share go to somebody else on
                the trip. Shared costs and bookings stay for the others, without your name. Safety copies are
                overwritten within a week.
              </li>
            </ul>
          ),
        },
        {
          id: 'rights',
          title: 'What you can do',
          body: (
            <>
              <ul>
                <li>
                  <strong>See and correct:</strong> your name, address and preferences are in{' '}
                  <Link to="/account" className={textButton}>
                    My account
                  </Link>
                  . The people you saved are in{' '}
                  <Link to="/travellers" className={textButton}>
                    My travellers
                  </Link>
                  .
                </li>
                <li>
                  <strong>Somebody saved you</strong> as a traveller, and you do not want that? Ask them to
                  delete it, or{' '}
                  <Link to="/contact?topic=MY_DATA" className={textButton}>
                    write to us
                  </Link>
                  .
                </li>
                <li>
                  <strong>Get a copy:</strong> &quot;Download my data&quot; on the same page. Tickets and papers are
                  only listed there. Save the files themselves on the page of the trip.
                </li>
                <li>
                  <strong>Delete:</strong> single trips on their page, or everything with &quot;Delete my
                  account&quot;.
                </li>
                <li>
                  <strong>Name somebody</strong> who may do this for you if you no longer can:{' '}
                  <Link to="/contact?topic=MY_DATA" className={textButton}>
                    write to us
                  </Link>
                  .
                </li>
              </ul>
              <p>
                You do not have to give a reason, and it costs nothing. If you are not happy with our answer,
                you can complain to the Data Protection Board of India.
              </p>
            </>
          ),
        },
        {
          id: 'children',
          title: 'Children',
          body: (
            <>
              <p>
                Accounts are for people of 18 years or older. Children are welcome on every trip: an adult
                plans it, and the ages of the children are enough for that. If a child has made an account,
                please{' '}
                <Link to="/contact?topic=MY_DATA" className={textButton}>
                  tell us
                </Link>{' '}
                and we delete it.
              </p>
              <p>
                You can save the name and the date of birth of a child for booking tickets. Please do that only
                if you are the parent or guardian, or if the parents agree. We use it for nothing else.
              </p>
            </>
          ),
        },
        {
          id: 'cookies',
          title: 'Cookies',
          body: (
            <>
              <p>
                We use one cookie, and only when you sign in. It keeps you signed in, and it goes away when
                you sign out. Your browser also remembers your last plan without an account, so that you find
                it again.
              </p>
              <p>
                There are no cookies for advertising or for counting visitors. That is why no window asks you
                about cookies.
              </p>
            </>
          ),
        },
        {
          id: 'safety',
          title: 'How we protect it',
          body: (
            <p>
              The connection to TripPilot is encrypted. Passwords are stored so that nobody can read them. You
              see where you are signed in and can sign out from there. If something goes wrong with your data,
              we tell you and the authorities, and what you should do.
            </p>
          ),
        },
        {
          id: 'contact',
          title: 'Questions and complaints',
          body: (
            <>
              <OperatorDetails />
              <p>
                You get a number at once, and an answer to a complaint within one month at the latest.
              </p>
            </>
          ),
        },
        {
          id: 'changes',
          title: 'When this policy changes',
          body: (
            <p>
              We ask you to agree again before we use your data in a new way. The date of the last change is
              at the end of this page.
            </p>
          ),
        },
      ]}
    />
  )
}

export default PrivacyPage
