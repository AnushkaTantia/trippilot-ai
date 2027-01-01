package com.trippilot.planning.plan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import com.trippilot.places.OpeningHours;
import com.trippilot.places.PlaceKind;
import com.trippilot.places.Point;
import com.trippilot.places.VisitInfo;
import com.trippilot.places.WeatherService.Climate;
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
        assertThat(plan.total()).isStrictlyBetween(plan.range().low(), plan.range().high());
        assertThat(plan.taxes()).as("a part of the total").isStrictlyBetween(plan.total().multiply(new BigDecimal("0.02")),
                plan.total().multiply(new BigDecimal("0.16")));
        // All flights at their highest price and all food at its dearest is not what usually happens.
        double dearest = items(plan).stream().mapToDouble(item -> item.offer() == null || item.offer().range() == null
                ? item.cost().doubleValue() * (item.type() == ItemType.MEAL ? 1.6 : 1)
                : item.offer().range().high().doubleValue()).sum();
        assertThat(plan.range().high().doubleValue()).isLessThan(dearest);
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

    private TripPlan planWithPalace(VisitInfo visit, PlanRequest request) {
        world.famousSight = new Point(FakeTravel.KOCHI.latitude() + 0.05, FakeTravel.KOCHI.longitude());
        world.famousVisit = visit;
        return world.assembler().assemble(request);
    }

    private static VisitInfo visit(Integer fee, String hours, String ticket) {
        return new VisitInfo(fee, VisitInfo.Source.CHECKED, hours, null, ticket, null, null);
    }

    private static Item palace(TripPlan plan) {
        return items(plan).stream().filter(item -> item.title().equals("Famous Palace")).findFirst().orElseThrow();
    }

    /** The trip goes from Wednesday to Monday. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"Fr-Su 06:00-18:30 | FRIDAY", "Sa 06:00-18:30 | SATURDAY",
            "Mo-We,Su 06:00-18:30 | SUNDAY"})
    void goesToASightOnADayWhenItIsOpen(String hours, DayOfWeek day) {
        TripPlan plan = planWithPalace(visit(250, hours, null),
                request(Transport.FLIGHT, Comfort.STANDARD, Pace.MODERATE, null, List.of()));

        assertThat(palace(plan).start().getDayOfWeek()).isEqualTo(day);
        assertThat(palace(plan).note()).startsWith("Entry ₹250 a person. Open 06:00 to 18:30, closed on");
        assertThat(palace(plan).cost()).isEqualByComparingTo("500");
        assertThat(palace(plan).costSource()).isEqualTo(TripPlan.CostSource.CHECKED);
    }

    @ParameterizedTest
    @CsvSource({"15:00-18:00", "'09:00-10:30,14:00-17:00'", "11:00-12:45", "16:30-18:15"})
    void staysWithinTheOpeningHours(String hours) {
        TripPlan plan = planWithPalace(visit(0, hours, null),
                request(Transport.FLIGHT, Comfort.STANDARD, Pace.MODERATE, null, List.of("famous")));

        Item palace = palace(plan);
        assertThat(OpeningHours.parse(hours).orElseThrow().on(palace.start().toLocalDate())).anyMatch(period ->
                !palace.start().toLocalTime().isBefore(period.from()) && !palace.end().toLocalTime().isAfter(period.to()));
        assertThat(palace.costSource()).isEqualTo(TripPlan.CostSource.NONE);
        LocalDateTime busyUntil = START.atStartOfDay();
        for (Item item : items(plan)) {
            if (item.end() != null) {
                assertThat(item.start()).as(item.title()).isAfterOrEqualTo(busyUntil);
                busyUntil = item.end();
            }
        }
    }

    @Test
    void saysWhyAFamousSightIsMissing() {
        TripPlan plan = planWithPalace(visit(100, "Jun-Oct 09:00-17:00", null),
                request(Transport.FLIGHT, Comfort.STANDARD, Pace.MODERATE, null, List.of()));

        assertThat(items(plan)).extracting(Item::title).doesNotContain("Famous Palace");
        assertThat(plan.warnings()).containsOnlyOnce(
                "Famous Palace is closed on the days you are there, so it is not in this plan.");
    }

    @Test
    void sightsWithTheSameTicketArePaidOnceADay() {
        world.sightsVisit = visit(40, null, "Kochi ticket");
        TripPlan plan = world.assembler().assemble(new PlanRequest("Bhubaneswar", "Kochi", START, START.plusDays(5),
                2, null, Transport.FLIGHT, null, Pace.PACKED, null, null, null));

        assertThat(plan.days()).allSatisfy(day -> {
            List<Item> withTicket = day.items().stream().filter(item -> item.title().startsWith("SIGHTS")).toList();
            assertThat(withTicket.stream().map(Item::cost).reduce(BigDecimal.ZERO, BigDecimal::add))
                    .isEqualByComparingTo(withTicket.isEmpty() ? "0" : "80");
        });
        assertThat(items(plan)).anyMatch(item -> item.note().startsWith("Included in the Kochi ticket"));
    }

    @Test
    void doesNotPlanATripToAPlaceThatIsClosed() {
        PlanRequest inWinter = new PlanRequest("Bhubaneswar", "Kedarnath", START, START.plusDays(5), 2, null,
                null, null, null, null, null, null);
        assertThatThrownBy(() -> world.assembler().assemble(inWinter))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("between May and October");
    }

    @Test
    void doesNotUseRoadsThatAreClosedInWinter() {
        world.flightPrice = 90000;
        PlanRequest byTrain = new PlanRequest("Bhubaneswar", "Leh", LocalDate.of(2027, 2, 10),
                LocalDate.of(2027, 2, 17), 2, null, Transport.TRAIN, null, null, null, null, null);

        TripPlan plan = world.assembler().assemble(byTrain);

        assertThat(items(plan)).extracting(Item::title).anyMatch(title -> title.startsWith("FLIGHT"))
                .noneMatch(title -> title.startsWith("TRAIN"));
        assertThat(plan.warnings()).anyMatch(warning -> warning.startsWith("Going by train does not fit"))
                .anyMatch(warning -> warning.contains("roads to Ladakh are closed"));
    }

    @Test
    void goesByTrainWhenTheRoadsAreOpen() {
        TripPlan plan = world.assembler().assemble(new PlanRequest("Bhubaneswar", "Leh", LocalDate.of(2027, 7, 10),
                LocalDate.of(2027, 7, 17), 2, null, Transport.TRAIN, null, null, null, null, null));

        assertThat(items(plan)).extracting(Item::title).anyMatch(title -> title.startsWith("TRAIN"));
    }

    @Test
    void staysInTheValleyAtTheEndOfTheRoad() {
        world.famousSight = new Point(30.735, 79.2);
        TripPlan plan = world.assembler().assemble(new PlanRequest("Bhubaneswar", "Kedarnath", LocalDate.of(2027, 6, 7),
                LocalDate.of(2027, 6, 11), 2, null, null, null, null, null, null, null));

        assertThat(items(plan)).extracting(Item::title).contains("SIGHTS 1").doesNotContain("Famous Palace");
        assertThat(plan.warnings()).anyMatch(warning -> warning.contains("on foot"));
    }

    @Test
    void tellsWhatTheWeatherIsUsuallyLike() {
        world.climate = new Climate(26, 40, 1, 10);
        TripPlan plan = world.assembler().assemble(request(Transport.FLIGHT, Comfort.STANDARD, Pace.RELAXED, null, List.of()));

        assertThat(plan.climate()).isEqualTo(world.climate);
        assertThat(plan.warnings()).anyMatch(warning -> warning.contains("very hot"));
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
