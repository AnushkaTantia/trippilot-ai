package com.trippilot.disruption;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.trippilot.disruption.DelayPlanner.Action;
import com.trippilot.disruption.DelayPlanner.Change;
import com.trippilot.disruption.DelayPlanner.Entry;
import com.trippilot.travel.OfferType;

class DelayPlannerTest {

    private static final LocalDateTime ARRIVAL = LocalDateTime.of(2027, 2, 10, 13, 0);

    @Test
    void changesOnlyWhatTheDelayAffects() {
        List<Change> changes = DelayPlanner.plan(ARRIVAL, 180, List.of(
                new Entry(1L, null, OfferType.CAB, "Cab to the station", ARRIVAL.minusHours(5)),
                new Entry(2L, null, OfferType.CAB, "Cab to the hotel", ARRIVAL.plusMinutes(30)),
                new Entry(null, 9L, null, "Fort", ARRIVAL.plusHours(2)),
                new Entry(3L, null, OfferType.RESTAURANT, "Early dinner", ARRIVAL.plusHours(4)),
                new Entry(4L, null, OfferType.HOTEL, "Hotel", ARRIVAL.plusHours(1)),
                new Entry(5L, null, OfferType.RESTAURANT, "Late dinner", ARRIVAL.plusHours(7))));

        assertThat(changes).extracting(Change::action)
                .containsExactly(Action.MOVE, Action.SKIP, Action.CANCEL, Action.LATER);
        assertThat(changes.getFirst().to()).isEqualTo(ARRIVAL.plusMinutes(210));
    }

    @Test
    void checkInMovesEvenAfterALongRideToTheHotel() {
        List<Change> changes = DelayPlanner.plan(ARRIVAL, 30, List.of(
                new Entry(1L, null, OfferType.HOTEL, "Hotel", ARRIVAL.plusMinutes(130))));

        assertThat(changes).extracting(Change::to).containsExactly(ARRIVAL.plusMinutes(160));
    }
}
