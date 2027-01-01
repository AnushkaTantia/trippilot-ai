# Payments, Cancelling and Tax

People pay on the websites of the railway, airlines and hotels. TripPilot takes money only in **demo booking**, which is off
by default and works in Razorpay's **test mode**, where no money moves. The backend refuses to start with other keys than
`rzp_test_`.

## Try the payment window

1. Make a free account at [Razorpay](https://dashboard.razorpay.com). Stay in **Test Mode**, and create a key under Account &
   Settings, API Keys.
2. Put the key and its secret into `.env`, which is never committed:

   ```
   DEMO_BOOKING=true
   RAZORPAY_KEY_ID=rzp_test_...
   RAZORPAY_KEY_SECRET=...
   ```

3. Start again. Plan a trip, save it, and choose "Try the demo payment" on the Booking tab.
4. Pay with the UPI address `success@razorpay`. With `failure@razorpay` the payment fails
   ([Razorpay's test addresses](https://razorpay.com/docs/payments/payments/test-upi-details/)).

What to check:

| Do | Expect |
|---|---|
| Pay with `success@razorpay` | All bookings confirmed. The payment is "captured" in Razorpay's dashboard |
| Pay with `failure@razorpay`, or close the window | Nothing is booked, and paying again works |
| Cancel one booking | The dashboard shows a part of the money as refunded, the same sum as on the page |
| Cancel the rest | The other refunds follow. The charges stay |

Webhooks need a public address. On a laptop the browser confirms the payment instead.

**State:** the code is tested against a server that behaves like Razorpay (`RazorpayGatewayTest`), and the whole way was tried
in a browser with such a stand-in. The real test window has not been opened yet.

## What cancelling costs

`CancellationRules` holds the rules. Before anything is cancelled, people see the charge. If it changes while they think, for
example because midnight passes, the server refuses and shows the new one.

**Trains**, for each traveller with a confirmed ticket, since April 2026:

| Time before departure | Charge |
|---|---|
| More than 72 hours | ₹240 in AC First Class, ₹200 in AC 2 Tier, ₹180 in AC 3 Tier and Chair Car, ₹120 in Sleeper, ₹60 in Second Sitting. In AC, 5% GST is added |
| 72 to 24 hours | 25% of the fare, at least the charge above |
| 24 to 8 hours | 50% of the fare, at least the charge above |
| Less than 8 hours | Everything |

A confirmed Tatkal ticket gives nothing back. RAC and waiting list cost ₹60 and GST until 30 minutes before departure.

Sources, read in December 2026: [Railwise](https://railwise.in/railway-refund-rules/),
[Rails and Routes](https://railsandroutes.com/articles/train-ticket-cancellation-charges-refund-rules),
[The Pioneer](https://dailypioneer.com/news/vaishnaw-announces-new-refund-rules-for-train-tickets).
They are not the railway itself, so every page says that only IRCTC knows the exact sum.

**Flights:** taxes and airport fees always come back. In the first 48 hours after booking on the airline's own website,
cancelling is free if a domestic flight is at least 7 days away
([rules of the DGCA since 26 March 2026](https://www.scconline.com/blog/post/2026/02/27/dgca-new-airline-ticket-refund-rules-2026/)).
Everything else depends on the fare.

**Hotels, buses and cabs** have their own rules. In demo booking we use typical ones.

## Tax

The prices in a plan are what people pay in the end, so GST is already inside. `Taxes` calculates how much:

| What | GST since 22 September 2025 |
|---|---|
| Hotel up to ₹7,500 a night | 5% |
| Hotel above ₹7,500 a night | 18% |
| Flight in economy, other classes | 5%, 18% |
| Trains and buses with AC | 5% |
| Trains and buses without AC | none |
| Cabs and restaurants | 5% |

Sources: [ClearTax](https://cleartax.in/s/impact-of-gst-hospitality-industry),
[Outlook Traveller](https://www.outlooktraveller.com/News/explained-new-gst-rates-and-what-they-mean-for-travel-in-india),
[TaxGuru on buses](https://taxguru.in/goods-and-service-tax/gst-rate-passenger-bus-services-56th-gst-council-meeting.html),
[GST Council](https://gstcouncil.gov.in/sites/default/files/2025-09/faq.pdf).

Booking websites add a fee of their own, for example
[₹10 to ₹30 at IRCTC](https://www.kotakneo.com/news/stocks/irctc-q1-earnings-upi-payments-convenience-fee-revenue/). We say so,
but do not calculate it. TripPilot makes no tax invoices, because it sells nothing: they come from the company where people
book. The receipt of demo booking says that it is not one.

**Look at all rules on this page again every six months.**
