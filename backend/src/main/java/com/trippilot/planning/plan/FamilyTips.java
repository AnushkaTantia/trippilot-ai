package com.trippilot.planning.plan;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.trippilot.planning.plan.Needs.Walking;
import com.trippilot.travel.OfferType;
import com.trippilot.travel.Party;

/** What families, older people and people who cannot walk far should know when they book. */
final class FamilyTips {

    private static final int LAP_AGE = 2;
    private static final int FREE_TRAIN_AGE = 5;
    private static final int FULL_TRAIN_AGE = 12;

    private FamilyTips() { }

    static List<String> of(PlanRequest request, Set<OfferType> booked) {
        Needs needs = request.needs();
        Party party = request.party();
        List<String> tips = new ArrayList<>();
        if (needs.wantsCalmDays() && !request.choices().hasOwnDays() && request.pace() != PlanRequest.Pace.RELAXED) {
            tips.add("We kept the days calm: fewer sights, and time to rest after lunch.");
        }
        if (booked.contains(OfferType.TRAIN)) {
            if (party.youngerThan(FREE_TRAIN_AGE) > 0) {
                tips.add("Children under 5 go by train for free if they share your berth. This plan counts on that.");
            }
            if (party.youngerThan(FULL_TRAIN_AGE) > party.youngerThan(FREE_TRAIN_AGE)) {
                tips.add("Children from 5 to 11 pay half on the train if they share your berth. "
                        + "This plan counts a berth of their own, at the full fare.");
            }
            if (needs.seniors() > 0) {
                tips.add("Enter the right age when you book the train. People over 60, and women from 45, "
                        + "get a lower berth if one is free.");
            }
        }
        if (booked.contains(OfferType.BUS)) {
            if (party.youngerThan(FREE_TRAIN_AGE) > 0) {
                tips.add("Small children often ride free on a bus if they sit on your lap, but every company has its own "
                        + "rule. This plan counts a seat for each child.");
            }
            if (needs.wantsCalmDays()) {
                tips.add("On the bus, choose seats near the front, or lower beds. Most buses have no toilet, "
                        + "so ask where they stop.");
            }
        }
        if (booked.contains(OfferType.FLIGHT) && party.youngerThan(LAP_AGE) > 0) {
            tips.add("Babies under 2 fly on your lap. Airlines take a fee for that, about ₹3,000 for each flight.");
        }
        if (needs.walking() == Walking.WHEELCHAIR) {
            if (booked.contains(OfferType.HOTEL)) {
                tips.add("Before you book the hotel, ask for a room and a bathroom without steps.");
            }
            if (booked.contains(OfferType.FLIGHT)) {
                tips.add("Ask the airline for wheelchair help when you book, at the latest 48 hours before the flight.");
            }
            if (booked.contains(OfferType.TRAIN)) {
                tips.add("Ask the station a day before about a wheelchair and help with boarding.");
            }
            if (booked.contains(OfferType.BUS)) {
                tips.add("Most long-distance buses have steps at the door. Ask the bus company before you book.");
            }
        } else if (booked.contains(OfferType.HOTEL)
                && (needs.walking() == Walking.LITTLE || needs.seniors() > 0)) {
            tips.add("Ask the hotel for a room on the ground floor or near a lift.");
        }
        if (booked.contains(OfferType.HOTEL) && party.needsExtraBed()) {
            tips.add("Ask the hotel for an extra bed. It can cost more, and is not in this plan.");
        }
        return tips;
    }
}
