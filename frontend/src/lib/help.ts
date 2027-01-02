/** Questions that people ask. "words" helps the search with what they may type instead. */
export interface Answer {
  id: string
  question: string
  text: string[]
  words?: string
  link?: { to: string; label: string }
}

interface Group {
  title: string
  answers: Answer[]
}

export const HELP: Group[] = [
  {
    title: 'Planning a trip',
    answers: [
      {
        id: 'start',
        question: 'How do I plan a trip?',
        text: [
          'Tell us where you start, where you want to go, when, and how many people travel. Everything else is optional.',
          'You get a plan for every day with trains, buses or flights, cabs, a hotel, sights, food and all costs. You do not need an account for this.',
        ],
        words: 'begin new make create itinerary',
        link: { to: '/plan', label: 'Plan a trip' },
      },
      {
        id: 'town',
        question: 'My town or village is not in the list',
        text: [
          'Type the first letters and wait a moment. If your village does not appear, choose the nearest bigger town.',
          'Spelling matters little: "Banaras" finds Varanasi.',
        ],
        words: 'city place not found village spelling',
      },
      {
        id: 'prices',
        question: 'Are the times and prices real?',
        text: [
          'The trains are real, with their names, numbers and stops. But their times come from an open timetable of 2016, and it does not say on which days a train runs. Every train has a link to check it.',
          'Prices are what people usually pay, with a low and a high end. For flights and hotels nobody can know them before you search. The real times and prices are on the website where you book, and they can change every day.',
          'Entry fees of well-known sights are checked by hand. Please look again before you go.',
        ],
        words: 'cost fare correct wrong accurate estimate range timetable old number',
      },
      {
        id: 'change',
        question: 'How do I change a plan?',
        text: [
          '"Compare and change" next to a train, bus, flight or hotel shows you others to choose from.',
          '"Change this day" lets you add, remove and move sights and meals. Every change can be undone.',
          'For a trip that you saved already, press "Change this plan" on its page first.',
        ],
        words: 'edit remove add move different hotel train undo',
      },
      {
        id: 'family',
        question: 'We travel with children, older people or a wheelchair',
        text: [
          'Say so in the planning form, under who travels and "Is walking hard for somebody?". The plan then has shorter days and less walking.',
          'Not every place tells us whether it has steps. If steps are a problem, please call before you go.',
        ],
        words: 'kids baby senior old parents disabled accessible steps walking',
      },
      {
        id: 'food',
        question: 'Can I get only vegetarian or Jain food?',
        text: [
          'Yes. Choose it in the planning form, and write down allergies too. We suggest restaurants that fit, as far as the map knows. Please ask again at the restaurant, above all with allergies.',
        ],
        words: 'veg vegan halal allergy nuts restaurant eat',
      },
      {
        id: 'ai',
        question: 'What is the AI chat?',
        text: [
          'You can describe your trip in your own words, and the AI asks about the rest. It needs an account, and it can make mistakes, so check what matters.',
          'If you do not want to use AI, use the form. It plans without it.',
        ],
        words: 'ai artificial intelligence robot chat bot talk openai',
        link: { to: '/privacy#who', label: 'What the AI gets to know' },
      },
    ],
  },
  {
    title: 'Booking and paying',
    answers: [
      {
        id: 'book',
        question: 'How do I book?',
        text: [
          'Save your trip and open the "Booking" tab. There is a list of what to book, with links to websites such as IRCTC, redBus or a hotel website. You book and pay there.',
          'Then tick it off here, with your booking number, so that everything is in one place.',
        ],
        words: 'ticket reserve buy irctc redbus hotel pay checklist',
        link: { to: '/trips', label: 'My trips' },
      },
      {
        id: 'tickets',
        question: 'Can I keep my tickets here?',
        text: [
          'Yes. Open your trip and choose "Tickets". Add the PDF, a photo or a screenshot of each ticket. Everybody on the trip can open it.',
          'Save the tickets on your phone too, because there is not always internet on the way. "Print the trip sheet" makes one page with all booking numbers, also as a PDF.',
          'Please add no pictures of Aadhaar cards, passports or bank cards.',
        ],
        words: 'ticket tickets pdf voucher upload file photo screenshot print paper document keep save invoice',
        link: { to: '/trips', label: 'My trips' },
      },
      {
        id: 'taxes',
        question: 'Are taxes and fees in the price?',
        text: [
          'Our estimates include GST. Below each price you see about how much it is.',
          'Not included is what a booking website takes for itself. You see that on its last page before you pay. TripPilot takes nothing.',
          'You need an invoice for your company? Type its GST number on the website where you book. The airline, the railway or the hotel makes the invoice.',
        ],
        words: 'gst tax taxes fee fees convenience charge extra invoice bill price included',
      },
      {
        id: 'travellers',
        question: 'Can I save the names and ages of my family?',
        text: [
          'Yes, in "My travellers". Save everybody once, with the name as on the ID card, the date of birth, and the berth, seat and meals they like.',
          'Then add them to a trip on its "Booking" tab. Their details stand next to each ticket, and "Copy details" takes them along.',
          'We do not ask for ID numbers. Type those only on the website where you book.',
        ],
        words: 'passenger passengers people traveller details add member child birth date name copy',
        link: { to: '/travellers', label: 'My travellers' },
      },
      {
        id: 'waiting-list',
        question: 'What do WL, RAC and CNF on my train ticket mean?',
        text: [
          'CNF, confirmed: you have a berth or a seat. RAC: you can board, but two people share one side berth and sit there, unless somebody else cancels.',
          'WL, waiting list: you have no place yet, and you cannot board with an online ticket like this. Some hours before the train leaves, the railway makes the final list. If nobody on the ticket has a place then, it is cancelled by itself and the money comes back, perhaps less a small fee.',
          'Choose the status under "Booking" when you tick off your ticket. Then the trip reminds you that it is not sure yet.',
        ],
        words: 'waiting waitlist wl rac cnf confirmed pnr status ticket train chart refund seat',
      },
      {
        id: 'berth',
        question: 'How do I get a lower berth for my parents?',
        text: [
          'Type the right age on IRCTC, choose "Lower berth" as the wish, and the quota "Lower berth" if you book for one or two people: women from 45 and men from 60 can use it.',
          'It is still a wish. If you get another berth, ask the ticket examiner on the train, and other passengers. Many are happy to swap.',
        ],
        words: 'senior older quota upper middle side seat preference sleep irctc',
      },
      {
        id: 'id-card',
        question: 'Which ID do we have to carry?',
        text: [
          'Every adult needs an original photo ID with the same name as on the ticket: Aadhaar, passport, driving licence or voter ID work almost everywhere. Many hotels do not take a PAN card.',
          'For children, take a school ID or birth certificate. For a baby on a plane, take the birth certificate.',
          'Rules can change. Look at your ticket, and ask the hotel before you go.',
        ],
        words: 'aadhaar aadhar passport pan licence voter identity proof document hotel check in airport children',
      },
      {
        id: 'hotel-details',
        question: 'Why are there no photos and reviews of the hotels?',
        text: [
          'They belong to other websites. Under "Compare and change", each hotel has a link to its photos and reviews on Google Maps, and to its rooms, prices and rules for cancelling on Booking.com.',
          'We show the address, phone number and what the hotel has when an open map knows them. Often it does not, so please call the hotel before you pay.',
        ],
        words: 'picture photo rating stars room facilities wifi ac lift parking breakfast hotel cancel',
      },
      {
        id: 'first',
        question: 'What should I book first?',
        text: [
          'Trains and flights first, because seats run out and prices rise. Then hotels, then buses. Cabs and restaurants can wait.',
        ],
        words: 'order when early waiting list',
      },
      {
        id: 'free',
        question: 'What does TripPilot cost?',
        text: ['Nothing. We never ask for a card number. If somebody asks you for money in our name, do not pay.'],
        words: 'price free pay card fraud scam money',
      },
      {
        id: 'cancel',
        question: 'How do I cancel, and do I get my money back?',
        text: [
          'Cancel where you booked. The refund comes from there and follows their rules. Deleting a trip here does not cancel your tickets.',
          'Under each booking, "Do you have to cancel?" says what usually comes back. For trains with a price it calculates the sum.',
        ],
        words: 'refund money back cancellation train bus flight hotel ticket booking',
        link: { to: '/cancellations', label: 'Cancelling and refunds' },
      },
    ],
  },
  {
    title: 'Travelling together',
    answers: [
      {
        id: 'invite',
        question: 'How do I invite family and friends?',
        text: [
          'Open your trip, then "Group", and create a link. Send it to them, for example with WhatsApp. They need an account to join. The link works for 7 days.',
          'You decide whether they can change the plan or only look, vote and comment.',
        ],
        words: 'share group link join member whatsapp',
        link: { to: '/trips', label: 'My trips' },
      },
      {
        id: 'costs',
        question: 'How do we split the costs?',
        text: [
          'Write down who paid what under "Costs" on the page of your trip. TripPilot works out who owes whom. You pay each other yourselves.',
          'If somebody joins later, TripPilot asks you whether they share the costs from before. Nothing changes until you say so.',
        ],
        words: 'expenses share owe money split bill later joined earlier',
      },
    ],
  },
  {
    title: 'Your account',
    answers: [
      {
        id: 'emails',
        question: 'I did not get the email with the code',
        text: [
          'Wait two minutes, then look in the folders for spam and promotions. Check that the address is typed correctly.',
          'Ask for a new code if it is still not there. Only the newest code works, for 30 minutes. If you have an account already, the email says so and contains no code.',
        ],
        words: 'otp mail verification spam not received confirm',
      },
      {
        id: 'password',
        question: 'I forgot my password',
        text: ['We send you a link with which you choose a new one. It works for 30 minutes.'],
        words: 'login sign in reset cannot',
        link: { to: '/forgot-password', label: 'Get a link' },
      },
      {
        id: 'phone-lost',
        question: 'I lost my phone, or somebody knows my password',
        text: [
          'Sign in on another device and change your password in "My account". That signs you out everywhere else, also on the lost phone.',
        ],
        words: 'stolen hacked security devices sign out',
        link: { to: '/account', label: 'My account' },
      },
      {
        id: 'data',
        question: 'How do I download or delete my data?',
        text: ['Both are in "My account", at the end of the page. You do not have to ask us.'],
        words: 'privacy remove account erase copy export',
        link: { to: '/account', label: 'My account' },
      },
    ],
  },
  {
    title: 'On the way',
    answers: [
      {
        id: 'emergency',
        question: 'I need help right now',
        text: [
          'Call 112 for police, fire brigade or ambulance. It is free and works everywhere in India.',
          'On a train, call 139. The helpline for tourists is 1363. TripPilot cannot help in an emergency.',
        ],
        words: 'emergency police ambulance danger accident sos doctor',
      },
      {
        id: 'late',
        question: 'My train, bus or flight is late',
        text: [
          'Ask the company with which you travel. For trains, call 139. Then call your hotel and your driver, if they are waiting.',
        ],
        words: 'delay delayed missed status',
      },
      {
        id: 'offline',
        question: 'Can I use my plan without internet?',
        text: [
          'Not yet. Before you leave, open each day of your plan and take screenshots. Under "Tickets" in your trip, save your tickets on your phone and print the trip sheet.',
        ],
        words: 'offline network print pdf',
      },
    ],
  },
]

const simple = (text: string) => text.toLowerCase().replace(/[^a-z0-9 ]+/g, ' ')

/** Words that say nothing about the question */
const SMALL = new Set(['a', 'an', 'the', 'i', 'my', 'me', 'we', 'to', 'do', 'does', 'is', 'it', 'how', 'can', 'of', 'in', 'on', 'for', 'and', 'not', 'did', 'what', 'get'])

/** The answers that contain what somebody typed, the best ones first. */
export function searchHelp(typed: string): Answer[] {
  const wanted = simple(typed).split(' ').filter((word) => word && !SMALL.has(word))
  if (wanted.length === 0) return []
  const found = HELP.flatMap((group) => group.answers).map((answer) => {
    const title = simple(` ${answer.question} ${answer.words ?? ''}`)
    const text = simple(` ${answer.text.join(' ')}`)
    // Only the start of a word counts: "ai" is not in "train". And "refunds" finds "refund".
    const points = wanted.map((word) => {
      const start = ` ${word.length > 4 ? word.slice(0, -1) : word}`
      return title.includes(start) ? 3 : text.includes(start) ? 1 : 0
    })
    return { answer, points: points.reduce<number>((sum, point) => sum + point, 0) }
  })
  return found
    .filter(({ points }) => points > 0)
    .sort((one, other) => other.points - one.points)
    .slice(0, 6)
    .map(({ answer }) => answer)
}
