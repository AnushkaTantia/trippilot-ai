package com.trippilot.planning.plan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.trippilot.places.PlaceKind;
import com.trippilot.places.Point;
import com.trippilot.planning.plan.PlanRequest.Comfort;
import com.trippilot.planning.plan.PlanRequest.Pace;
import com.trippilot.planning.plan.PlanRequest.Transport;
import com.trippilot.planning.plan.TripPlan.Item;
import com.trippilot.planning.plan.TripPlan.ItemType;

class PlanAssemblerTest {

    private static final LocalDate START = LocalDate.of(2027, 2, 10);

    private final FakeTravel world = new FakeTravel();

    @ParameterizedTest
    @EnumSource(names = {"ANY", "TRAIN", "FLIGHT"})
    void timelineNeverOverlapsAndEndsAtHomeInTime(Transport transport) {
        TripPlan plan = world.assembler().assemble(request(transport, Comfort.STANDARD, Pace.PACKED, null, List.of()));

        LocalDateTime busyUntil = START.atStartOfDay();
        for (Item item : items(plan)) {
            if (item.end() != null) {
                assertThat(item.start()).as(item.title()).isAfterOrEqualTo(busyUntil);
                assertThat(item.end()).as(item.title()).isAfter(item.start());
                busyUntil = item.end();
            }
        }
        assertThat(items(plan).getLast().title()).isEqualTo("Cab home");
        assertThat(busyUntil.toLocalDate()).isBeforeOrEqualTo(START.plusDays(5));
    }

    @Test
    void planCoversTheWholeTripFromDoorToDoor() {
        TripPlan plan = world.assembler().assemble(request(Transport.FLIGHT, Comfort.STANDARD, Pace.MODERATE, null, List.of()));

        assertThat(items(plan)).extracting(Item::type)
                .startsWith(ItemType.CAB, ItemType.TRAVEL, ItemType.CAB, ItemType.STAY)
                .endsWith(ItemType.CAB, ItemType.TRAVEL, ItemType.CAB)
                .contains(ItemType.VISIT, ItemType.MEAL);
        assertThat(plan.days()).hasSize(6);
    }

    @Test
    void totalIsTheSumOfEveryLine() {
        TripPlan plan = world.assembler().assemble(request(Transport.ANY, Comfort.STANDARD, Pace.MODERATE, null, List.of()));

        BigDecimal sum = items(plan).stream().map(Item::cost).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(plan.total()).isEqualByComparingTo(sum);
        assertThat(plan.costs().values().stream().reduce(BigDecimal.ZERO, BigDecimal::add))
                .isEqualByComparingTo(sum);
    }

    @Test
    void dropsToACheaperLevelWhenTheBudgetIsTight() {
        BigDecimal premium = world.assembler()
                .assemble(request(Transport.FLIGHT, Comfort.PREMIUM, Pace.MODERATE, null, List.of())).total();

        TripPlan plan = world.assembler().assemble(request(Transport.FLIGHT, Comfort.PREMIUM, Pace.MODERATE,
                premium.subtract(BigDecimal.ONE), List.of()));

        assertThat(plan.comfort()).isEqualTo(Comfort.STANDARD);
        assertThat(plan.total()).isLessThan(premium);
        assertThat(plan.warnings()).anyMatch(warning -> warning.contains("did not fit your budget"));
    }

    @Test
    void saysSoWhenNothingFitsTheBudget() {
        TripPlan plan = world.assembler().assemble(request(Transport.ANY, Comfort.STANDARD, Pace.MODERATE,
                BigDecimal.valueOf(1000), List.of()));

        assertThat(plan.comfort()).isEqualTo(Comfort.BUDGET);
        assertThat(plan.warnings().getFirst()).contains("more than your budget");
    }

    @Test
    void includesPlacesTheUserAskedForAndSkipsExcludedOnes() {
        PlanRequest request = new PlanRequest("Bhubaneswar", "Kochi", START, START.plusDays(5), 2, null,
                Transport.FLIGHT, Comfort.STANDARD, Pace.RELAXED, List.of(PlaceKind.TEMPLES),
                List.of("TEMPLES-12"), List.of("SIGHTS-1"));

        List<String> visits = items(world.assembler().assemble(request)).stream()
                .filter(item -> item.type() == ItemType.VISIT).map(Item::title).toList();

        assertThat(visits).contains("TEMPLES 12").doesNotContain("SIGHTS 1").doesNotHaveDuplicates();
    }

    @Test
    void seesTheBestKnownSightFirstEvenIfOthersAreNearer() {
        world.famousSight = new Point(FakeTravel.KOCHI.latitude() + 0.2, FakeTravel.KOCHI.longitude());

        TripPlan plan = world.assembler().assemble(request(Transport.FLIGHT, Comfort.STANDARD, Pace.RELAXED, null, List.of()));

        assertThat(items(plan)).extracting(Item::title).contains("Famous Palace");
    }

    @Test
    void relaxedPaceMeansAtMostTwoVisitsADay() {
        TripPlan plan = world.assembler().assemble(request(Transport.FLIGHT, Comfort.STANDARD, Pace.RELAXED, null, List.of()));

        assertThat(plan.days()).allSatisfy(day -> assertThat(day.items().stream()
                .filter(item -> item.type() == ItemType.VISIT)).hasSizeLessThanOrEqualTo(2));
    }

    @Test
    void choosesAnotherWayWhenTheTripIsTooShortForTheTrain() {
        PlanRequest twoDays = new PlanRequest("Bhubaneswar", "Kochi", START, START.plusDays(1), 2, null,
                Transport.TRAIN, null, null, null, null, null);

        TripPlan plan = world.assembler().assemble(twoDays);
        assertThat(plan.warnings()).anyMatch(warning -> warning.contains("Going by train does not fit"));
        assertThat(items(plan)).extracting(Item::title).anyMatch(title -> title.startsWith("FLIGHT"));
    }

    @Test
    void explainsWhenNothingFitsTheDates() {
        world.flightHour = 23;
        PlanRequest twoDays = new PlanRequest("Bhubaneswar", "Kochi", START, START.plusDays(1), 2, null,
                Transport.TRAIN, null, null, null, null, null);

        assertThatThrownBy(() -> world.assembler().assemble(twoDays))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("needs more time");
    }

    @Test
    void saysHowItUnderstoodAnotherName() {
        TripPlan plan = world.assembler().assemble(new PlanRequest("Bhubaneswar", "Cochin", START,
                START.plusDays(4), 2, null, null, null, null, null, null, null));

        assertThat(plan.warnings()).anyMatch(warning -> warning.contains("understood \"Cochin\" as Kochi"));
    }

    @Test
    void rejectsPastDatesAndUnknownPlaces() {
        assertThatThrownBy(() -> world.assembler().assemble(new PlanRequest("Bhubaneswar", "Kochi",
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 5), 2, null, null, null, null, null, null, null)))
                .hasMessageContaining("past");
        assertThatThrownBy(() -> world.assembler().assemble(new PlanRequest("Bhubaneswar", "Atlantis",
                START, START.plusDays(3), 2, null, null, null, null, null, null, null)))
                .hasMessageContaining("Atlantis");
    }

    private static PlanRequest request(Transport transport, Comfort comfort, Pace pace, BigDecimal budget,
            List<String> include) {
        return new PlanRequest("Bhubaneswar", "Kochi", START, START.plusDays(5), 2, budget, transport,
                comfort, pace, List.of(PlaceKind.NATURE, PlaceKind.TEMPLES), include, List.of());
    }

    private static List<Item> items(TripPlan plan) {
        return plan.days().stream().flatMap(day -> day.items().stream()).toList();
    }
}
