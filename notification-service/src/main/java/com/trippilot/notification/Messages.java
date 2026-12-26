package com.trippilot.notification;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

/** Turns events into words. */
final class Messages {

    record Message(String title, String text) { }

    private Messages() {
    }

    /** Empty for events that nobody needs to be told about. */
    static Optional<Message> describe(TripEvent event) {
        String trip = event.tripTitle();
        return Optional.ofNullable(switch (event.type()) {
            case "PaymentCaptured" -> new Message("Payment received",
                    "We received " + amount(event) + " for " + trip + " and are booking everything now.");
            case "BookingConfirmed" -> new Message("Your trip is booked",
                    "Everything for " + trip + " is confirmed. Have a great trip!");
            case "BookingFailed" -> new Message("We could not book your trip",
                    event.text("reason") + " We cancelled the other bookings for " + trip
                            + " and refunded " + amount(event) + ".");
            case "BookingCancelled" -> new Message("Your trip is cancelled",
                    "All bookings for " + trip + " are cancelled and " + amount(event) + " was refunded.");
            case "DisruptionDetected" -> new Message("Your trip needs a change",
                    event.text("summary") + " Open " + trip + " to see the new plan and approve it.");
            case "DisruptionResolved" -> new Message("Your plan is updated",
                    "The changes to " + trip + " are done.");
            case "MemberJoined" -> new Message("Someone joined your trip",
                    event.text("name") + " joined " + trip + ".");
            default -> null;
        });
    }

    private static String amount(TripEvent event) {
        String[] parts = new BigDecimal(event.text("amount")).setScale(2, RoundingMode.HALF_UP)
                .toPlainString().split("\\.");
        // Indian grouping, which Java does not have: 1,31,874
        String rupees = parts[0].replaceAll("(\\d)(?=(\\d\\d)+\\d$)", "$1,");
        return "₹" + rupees + (parts[1].equals("00") ? "" : "." + parts[1]);
    }
}
