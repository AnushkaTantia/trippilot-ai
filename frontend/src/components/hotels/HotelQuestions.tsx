/** Nobody publishes this for all hotels, so people have to look or ask. */
function HotelQuestions({ hasChildren }: { hasChildren: boolean }) {
  return (
    <details className="rounded-xl border border-slate-200 bg-white px-4 py-3">
      <summary className="cursor-pointer font-medium text-slate-800">What to check before you pay</summary>
      <ul className="mt-3 list-disc space-y-1.5 pl-5 text-slate-700">
        <li>
          <strong>Cancelling:</strong> until which day is it free? Take a room with free cancellation as long as
          your train or flight is not sure.
        </li>
        <li>
          <strong>Price:</strong> are taxes and breakfast included? Do you pay now or at the hotel?
        </li>
        <li>
          <strong>Room:</strong> how many beds, a bathroom of its own, hot water, air conditioning?
          {hasChildren && ' Do children sleep free, and is there an extra bed?'}
        </li>
        <li>
          <strong>Older people:</strong> is there a lift, or a room on the ground floor?
        </li>
        <li>
          <strong>Arriving:</strong> from what time can you check in? Tell them if you come late at night or
          early in the morning.
        </li>
        <li>
          <strong>ID:</strong> which cards do they take? Some hotels refuse local guests or couples who are not
          married. A call saves trouble.
        </li>
        <li>
          <strong>Photos and guests:</strong> look at pictures that guests took, and read the newest reviews.
        </li>
      </ul>
    </details>
  )
}

export default HotelQuestions
