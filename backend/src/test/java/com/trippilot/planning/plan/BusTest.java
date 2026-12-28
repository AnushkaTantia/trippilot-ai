package com.trippilot.planning.plan;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.trippilot.planning.plan.Needs.Walking;
import com.trippilot.planning.plan.PlanRequest.Comfort;
import com.trippilot.planning.plan.PlanRequest.Transport;
import com.trippilot.planning.plan.TripOptions.Fare;
import com.trippilot.planning.plan.TripOptions.JourneyOption;
import com.trippilot.planning.plan.TripPlan.Item;
import com.trippilot.planning.plan.TripPlan.ItemType;
import com.trippilot.travel.OfferType;

/** Many towns in India have no railway, and people go there by bus. */
class BusTest {

    private static final LocalDate START = LocalDate.of(2027, 2, 10);

    private final FakeTravel world = new FakeTravel();

    @BeforeEach
    void leaveTheRailwayBehind() {
        world.isFarFromTheRailway = true;
    }

    private TripPlan plan(Transport transport, Comfort comfort, Needs needs) {
        return plan("Rayagada", transport, comfort, needs);
    }

    private TripPlan plan(String town, Transport transport, Comfort comfort, Needs needs) {
        return world.assembler().assemble(new PlanRequest("Bhubaneswar", town, START, START.plusDays(4), 2, null,
                transport, comfort, null, null, null, null, needs, null));
    }

    private static Item wayThere(TripPlan plan) {
        return plan.days().stream().flatMap(day -> day.items().stream())
                .filter(item -> item.type() == ItemType.TRAVEL).findFirst().orElseThrow();
    }

    private static OfferType typeOf(TripPlan plan) {
        return wayThere(plan).offer().type();
    }

    @Test
    void theBusIsChosenWhereItIsTheBestWay() {
        TripPlan plan = plan(null, null, null);

        assertThat(typeOf(plan)).isEqualTo(OfferType.BUS);
        assertThat(wayThere(plan).note()).startsWith("AC seat. Arrives about");
        assertThat(plan.days().getFirst().items().getFirst().title()).isEqualTo("Cab to A bus stand");
        // Half an hour before it leaves is early enough.
        assertThat(plan.days().getFirst().items().getFirst().end()).isEqualTo(START.atTime(8, 30));
    }

    @Test
    void lowCostMeansAnOrdinaryBus() {
        assertThat(wayThere(plan(Transport.BUS, Comfort.BUDGET, null)).note()).startsWith("Ordinary seat");
    }

    @Test
    void longBusRidesAreNothingForSmallChildrenAndOlderPeople() {
        world.busHours = 8;
        Needs family = new Needs(List.of(3), 0, null, null, null);
        Needs grandparents = new Needs(null, 1, null, null, null);

        for (Needs needs : List.of(family, grandparents)) {
            assertThat(typeOf(plan(Transport.ANY, null, needs))).isEqualTo(OfferType.CAB);
        }
        // But who asks for a bus gets it, with the advice that helps.
        TripPlan asked = plan(Transport.BUS, null, family);
        assertThat(typeOf(asked)).isEqualTo(OfferType.BUS);
        assertThat(asked.warnings()).anyMatch(tip -> tip.contains("no toilet"))
                .anyMatch(tip -> tip.contains("a seat for each child"));
    }

    @Test
    void aLongBusRideIsBetterThanNoPlan() {
        world.busHours = 8;

        assertThat(typeOf(plan("Koraput", Transport.ANY, null, new Needs(List.of(3), 0, null, null, null))))
                .isEqualTo(OfferType.BUS);
    }

    @Test
    void nobodyInAWheelchairIsSentToABusUnasked() {
        Needs wheelchair = new Needs(null, 0, Walking.WHEELCHAIR, null, null);

        assertThat(typeOf(plan(Transport.ANY, null, wheelchair))).isEqualTo(OfferType.CAB);
        assertThat(plan(Transport.BUS, null, wheelchair).warnings()).anyMatch(tip -> tip.contains("steps at the door"));
    }

    @Test
    void busesCanBeComparedAndChosen() {
        TripPlan plan = plan(Transport.ROAD, null, null);
        assertThat(typeOf(plan)).isEqualTo(OfferType.CAB);

        JourneyOption bus = world.assembler().options(plan).outbound().stream()
                .filter(option -> option.type() == OfferType.BUS).findFirst().orElseThrow();
        assertThat(bus.fares()).extracting(Fare::name).containsExactly("Ordinary seat", "AC seat");
        assertThat(bus.doorToDoorMinutes()).isGreaterThan(bus.minutes());

        TripPlan changed = world.assembler().choose(plan, new Choices(bus.fares().getFirst().key(), null, null, null,
                null, null));
        assertThat(typeOf(changed)).isEqualTo(OfferType.BUS);
        assertThat(wayThere(changed).note()).startsWith("Ordinary seat");
    }

    @Test
    void saysWhenNoBusGoesThatFar() {
        world.isFarFromTheRailway = false;
        TripPlan plan = world.assembler().assemble(new PlanRequest("Bhubaneswar", "Kochi", START, START.plusDays(5), 2,
                null, Transport.BUS, null, null, null, null, null));

        assertThat(plan.warnings()).contains("Going by bus does not fit this trip, so we chose another way to travel.");
    }
}
