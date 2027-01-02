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
            case "BookingItemCancelled" -> new Message("Part of your trip is cancelled",
                    "One booking for " + trip + " is cancelled, the others stay. You got back " + amount(event)
                            + " in total so far.");
            case "DisruptionDetected" -> new Message("Your trip needs a change",
                    event.text("summary") + " Open " + trip + " to see the new plan and approve it.");
            case "DisruptionResolved" -> new Message("Your plan is updated",
                    "The changes to " + trip + " are done.");
            case "MemberJoined" -> new Message("Someone joined your trip",
                    event.text("name") + " joined " + trip + "." + (event.text("hasCosts").equals("true")
                            ? " There are costs from before. The owner can share them under Costs." : ""));
            case "MoneyReturned" -> new Message("You got money back",
                    "We paid back a part of " + trip + ". You got back " + amount(event) + " in total so far.");
            case "RegistrationCode" -> new Message(event.text("code") + " is your TripPilot code",
                    "Your code is " + event.text("code") + ". Type it on the TripPilot page that asks for it."
                            + " It works for 30 minutes.\n\nIf this was not you, you can ignore this email.");
            case "AlreadyRegistered" -> new Message("You already have a TripPilot account",
                    "Somebody, probably you, wanted to use this address for an account, but it has one already."
                            + " Please sign in. If you forgot your password, choose a new one here:\n\n"
                            + event.text("link") + "\n\nIf this was not you, you can ignore this email.");
            case "PasswordForgotten" -> new Message("Choose a new password for TripPilot",
                    "Open this link to choose a new password. It works once, for 30 minutes:\n\n"
                            + event.text("link") + "\n\nIf this was not you, you can ignore this email."
                            + " Your password stays as it is.");
            case "PasswordChanged" -> new Message("Your TripPilot password was changed",
                    "You have a new password, and all other devices are signed out."
                            + "\n\nIf this was not you, choose another password now:\n\n" + event.text("link"));
            case "EmailChanged" -> new Message("Your TripPilot email address was changed",
                    "Your account now uses " + event.text("email") + ". Please sign in with that address from now on."
                            + "\n\nIf this was not you, somebody else knows your password.");
            case "AccountDeleted" -> new Message("Your TripPilot account is deleted",
                    "Your account and your data are deleted. Shared trips and costs stay for the others,"
                            + " without your name."
                            + "\n\nThank you for travelling with us. You can come back whenever you like.");
            case "OwnerChanged" -> new Message("Your trip has a new owner",
                    event.text("name") + " looks after " + trip + " now, because the owner left TripPilot.");
            case "ContactReceived" -> new Message("We got your message (" + event.text("reference") + ")",
                    "Thank you for writing to us. A person reads your message and answers to this address,"
                            + " complaints within one month at the latest."
                            + "\n\nYour number is " + event.text("reference") + ". Please name it if you write again."
                            + "\n\nIf this was not you, you can ignore this email.");
            case "ContactAnswer" -> new Message("Our answer to your message " + event.text("reference"),
                    event.text("answer") + "\n\nDo you have another question? "
                            + (event.text("replyTo").isEmpty() ? "Write" : "Answer this email, or write")
                            + " to us again on the contact page.\n\n---\nYou wrote:\n" + event.text("message"));
            case "AccountBlocked" -> new Message("Your TripPilot account is blocked",
                    "We blocked your account, and you are signed out everywhere. The reason:\n\n" + event.text("reason")
                            + "\n\nYour trips are not deleted. If you think that this is a mistake, write to us on the"
                            + " contact page. You do not have to sign in for that.");
            case "AccountUnblocked" -> new Message("Your TripPilot account is open again",
                    "You can sign in again, and all your trips are still there.");
            case "Alarm" -> new Message("Problem: " + event.text("title"),
                    event.text("text") + "\n\nLook at it in the admin area:\n" + event.text("link"));
            case "AlarmOver" -> new Message("Over: " + event.text("title"),
                    "This problem is over. It was: " + event.text("text") + "\n\n" + event.text("link"));
            case "ContactMessage" -> new Message(event.text("topic") + " " + event.text("reference") + " from "
                    + event.text("name"),
                    event.text("message") + "\n\n---\n" + event.text("name") + ", " + event.text("replyTo")
                            + "\nAnswer this email to write to them.");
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
