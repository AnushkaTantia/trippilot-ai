# Where the Prices Come From

There is no free source of live prices for trains, flights and hotels in India. TripPilot therefore calculates what people
usually pay, and always shows a low and a high end. The formulas are in `Prices` in `provider-simulator`. All sources were
read in December 2026.

**Look at them again every six months**, or when the railway changes its fares. Then change the numbers and
`Prices.AS_OF`, which is the month that people see.

| What | How | Source |
|---|---|---|
| Mail and Express trains | Fares of three routes for Sleeper and AC 3 Tier, and in between by distance. AC 2 Tier costs about 1.43 times as much as AC 3 Tier | [Fares after the change of 26 December 2025](https://patnapress.com/rail-fare-hike-delhi-mumbai-kolkata-sleeper-general/) |
| Rajdhani, Duronto, Shatabdi | A price for each kilometre and class. Up to 45% more, because they get dearer as they fill up | [Price per kilometre of each kind of train](https://www.businesstoday.in/latest/trends/photo/vande-bharat-costs-rs2-19-a-km-ordinary-class-20-paise-what-indias-trains-charge-per-km-567077-2026-11-12) |
| Flights | ₹3,750 and ₹3.67 for each kilometre, which fits the averages of three big routes. From 40% less to 50% more. With a change 15% more | [Average fares of the Ministry of Civil Aviation](https://www.freepressjournal.in/business/flying-between-smaller-indian-cities-gets-costlier-than-metro-routes-in-terms-of-fare-growth-airfares-rise-2129-since-2023-moca-data) |
| Hotels | Three levels with a wide range. Averages of hotel chains are ₹4,049 for simple ones and ₹13,379 for luxury ones; small hotels cost less | [Indian hotel industry 2025](https://mmrhotels.com/resources/indian-hospitality-industry/) |
| Buses, cabs, meals | Our own estimate | |

How much of a price is GST, and what cancelling costs: [payments, cancelling and tax](payments.md).

## What we do not know

- **The class of a hotel.** OpenStreetMap seldom has it. Only a name such as "Guest House" or "Taj" tells it. All others are
  priced like a normal hotel, and people can see that we do not know it.
- **Festivals and long weekends**, when everything costs more.
- **The price of a whole trip.** Its range is smaller than all low or all high ends together, because hardly any trip has the
  dearest flight, hotel and food at once.
