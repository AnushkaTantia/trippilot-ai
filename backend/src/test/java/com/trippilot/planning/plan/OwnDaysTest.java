package com.trippilot.planning.plan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.trippilot.places.PlaceKind;
import com.trippilot.places.Point;
import com.trippilot.places.VisitInfo;
import com.trippilot.places.VisitInfo.Source;
import com.trippilot.planning.plan.Choices.Skip;
import com.trippilot.planning.plan.DayPlan.Kind;
import com.trippilot.planning.plan.DayPlan.Stop;
import com.trippilot.planning.plan.PlanRequest.Pace;
import com.trippilot.planning.plan.PlanRequest.Transport;
import com.trippilot.planning.plan.TripPlaces.SightOption;
import com.trippilot.planning.plan.TripPlan.Category;
import com.trippilot.planning.plan.TripPlan.Item;
import com.trippilot.planning.plan.TripPlan.ItemType;

import tools.jackson.databind.json.JsonMapper;

/** People remove, add, move and re-time what they do on a day. */
class OwnDaysTest {

    private static final LocalDate START = LocalDate.of(2027, 2, 10);
    private static final LocalDate SECOND = START.plusDays(1);
    private static final LocalDate LAST = START.plusDays(5);

    private final FakeTravel world = new FakeTravel();

    private TripPlan plan(Pace pace) {
        return world.assembler().assemble(new PlanRequest("Bhubaneswar", "Kochi", START, LAST, 2, null,
                Transport.FLIGHT, null, pace, null, null, null));
    }

    /** What the website sends: the days as they are on the screen. */
    private static List<DayPlan> daysOf(TripPlan plan) {
        return plan.days().stream().map(day -> new DayPlan(day.date(), day.items().stream()
                .filter(item -> item.type() == ItemType.VISIT || item.type() == ItemType.MEAL)
                .map(item -> new Stop(item.type() == ItemType.VISIT ? Kind.VISIT
                        : item.place() == null ? Kind.LUNCH : Kind.DINNER,
                        item.place() == null ? null : item.place().id(), item.title(), null, null))
                .toList())).toList();
    }

    private static Choices withDays(TripPlan plan, List<DayPlan> days) {
        Choices old = plan.request().choices();
        return new Choices(old.outbound(), old.inbound(), old.hotel(), old.arriveAt(), old.leaveAt(), old.skip(), days);
    }

    private TripPlan change(TripPlan plan, LocalDate date, List<Stop> stops) {
        return world.assembler().choose(plan, withDays(plan, daysOf(plan).stream()
                .map(day -> day.date().equals(date) ? new DayPlan(date, stops) : day).toList()));
    }

    private static List<Stop> stops(TripPlan plan, LocalDate date) {
        return new ArrayList<>(daysOf(plan).stream().filter(day -> day.date().equals(date))
                .findFirst().orElseThrow().stops());
    }

    private static List<Item> items(TripPlan plan, LocalDate date) {
        return plan.days().stream().filter(day -> day.date().equals(date)).findFirst().orElseThrow().items();
    }

    private static List<String> titles(TripPlan plan, LocalDate date) {
        return items(plan, date).stream().filter(item -> item.type() != ItemType.CAB).map(Item::title).toList();
    }

    private static Item item(TripPlan plan, LocalDate date, String title) {
        return items(plan, date).stream().filter(item -> item.title().equals(title)).findFirst().orElseThrow();
    }

    private static Stop sight(int number, String start, Integer minutes) {
        return new Stop(Kind.VISIT, "SIGHTS-" + number, "SIGHTS " + number,
                start == null ? null : LocalTime.parse(start), minutes);
    }

    private static Stop event(String title, String start, Integer minutes) {
        return new Stop(Kind.EVENT, null, title, start == null ? null : LocalTime.parse(start), minutes);
    }

    @ParameterizedTest
    @EnumSource(Pace.class)
    void nothingChangesWhenPeopleKeepTheDaysAsTheyAre(Pace pace) {
        world.sightsVisit = new VisitInfo(200, Source.CHECKED, "10:00-17:00", 75, null, null, List.of());
        TripPlan plan = plan(pace);

        TripPlan same = world.assembler().choose(plan, withDays(plan, daysOf(plan)));

        assertThat(same.total()).isEqualByComparingTo(plan.total());
        for (TripPlan.Day day : plan.days()) {
            assertThat(items(same, day.date())).usingRecursiveComparison().ignoringFields("offer").isEqualTo(day.items());
        }
        assertThat(same.warnings()).noneMatch(warning -> warning.startsWith("Day "));
    }

    @Test
    void aRemovedSightStaysAwayAndTheOtherDaysStayTheSame() {
        TripPlan plan = plan(Pace.MODERATE);
        List<Stop> stops = stops(plan, SECOND);
        Stop removed = stops.stream().filter(stop -> stop.kind() == Kind.VISIT).findFirst().orElseThrow();
        stops.remove(removed);

        TripPlan changed = change(plan, SECOND, stops);

        assertThat(changed.days()).flatExtracting(TripPlan.Day::items).extracting(Item::title)
                .doesNotContain(removed.title());
        assertThat(titles(changed, START.plusDays(2))).isEqualTo(titles(plan, START.plusDays(2)));
        assertThat(changed.total()).isLessThan(plan.total());
    }

    @Test
    void theOrderIsWhatPeopleChose() {
        TripPlan plan = plan(Pace.MODERATE);
        List<Stop> stops = new ArrayList<>(List.of(sight(1, null, null), sight(2, null, null), sight(3, null, null)));
        Collections.reverse(stops);

        TripPlan changed = change(plan, SECOND, stops);

        assertThat(titles(changed, SECOND)).containsExactly("SIGHTS 3", "SIGHTS 2", "SIGHTS 1");
        assertThat(items(changed, SECOND)).extracting(Item::start).isSorted();
    }

    @Test
    void timesAndLengthsAreFollowedAlsoAtSunrise() {
        TripPlan changed = change(plan(Pace.MODERATE), SECOND,
                List.of(sight(1, "06:15", 45), sight(2, "15:00", 120), event("Tea with Meera", null, null)));

        assertThat(item(changed, SECOND, "SIGHTS 1").start()).isEqualTo(SECOND.atTime(6, 15));
        assertThat(item(changed, SECOND, "SIGHTS 1").end()).isEqualTo(SECOND.atTime(7, 0));
        assertThat(item(changed, SECOND, "SIGHTS 2").end()).isEqualTo(SECOND.atTime(17, 0));
        Item tea = item(changed, SECOND, "Tea with Meera");
        assertThat(tea.type()).isEqualTo(ItemType.EVENT);
        assertThat(tea.start()).isEqualTo(SECOND.atTime(17, 0));
        assertThat(tea.cost()).isZero();
        // The cab comes before the first ride.
        assertThat(items(changed, SECOND).getFirst().type()).isEqualTo(ItemType.CAB);
        assertThat(items(changed, SECOND).getFirst().start()).isBefore(SECOND.atTime(6, 15));
    }

    @Test
    void nobodyIsAtTwoPlacesAtOnce() {
        TripPlan changed = change(plan(Pace.MODERATE), SECOND, List.of(sight(1, "10:00", 180), sight(2, "11:00", null)));

        assertThat(item(changed, SECOND, "SIGHTS 2").start()).isAfter(SECOND.atTime(13, 0));
        assertThat(changed.warnings()).anyMatch(
                warning -> warning.startsWith("Day 2: you cannot be at SIGHTS 2 by 11:00. The plan says 13:"));
    }

    @Test
    void aRestaurantAtNoonIsALunch() {
        TripPlan changed = change(plan(Pace.MODERATE), SECOND, List.of(
                new Stop(Kind.DINNER, "RESTAURANT-4", "Dinner at RESTAURANT 4", LocalTime.of(12, 30), null),
                new Stop(Kind.DINNER, "closed", "Dinner at the old place", null, null)));

        assertThat(titles(changed, SECOND)).containsExactly("Lunch at RESTAURANT 4", "Dinner at RESTAURANT 1");
    }

    @Test
    void aDayWithoutPlansIsFree() {
        TripPlan changed = change(plan(Pace.MODERATE), SECOND, List.of());

        assertThat(items(changed, SECOND)).isEmpty();
        assertThat(changed.days().get(1).title()).isEqualTo("Travel day");
    }

    @Test
    void saysWhenASightIsClosed() {
        world.famousSight = new Point(FakeTravel.KOCHI.latitude() + 0.02, FakeTravel.KOCHI.longitude());
        world.famousVisit = new VisitInfo(50, Source.CHECKED, "Mo-We,Fr-Su 10:00-17:00", 60, null, null, List.of());
        TripPlan plan = plan(Pace.MODERATE);
        // The second day is a Thursday, and the third a Friday.
        Stop palace = new Stop(Kind.VISIT, "famous", "Famous Palace", null, null);
        Stop early = new Stop(Kind.VISIT, "famous", "Famous Palace", LocalTime.of(8, 0), null);

        assertThat(change(plan, SECOND, List.of(palace)).warnings())
                .contains("Day 2: Famous Palace is closed on this day (Thursday).");
        assertThat(change(plan, START.plusDays(2), List.of(early)).warnings()).contains(
                "Day 3: Famous Palace is not open all the time you want to be there. "
                        + "Open 10:00 to 17:00, closed on Thursdays.");
        assertThat(change(plan, START.plusDays(2), List.of(palace)).warnings())
                .noneMatch(warning -> warning.contains("Famous Palace"));
    }

    /** In February the sun rises in Kochi at about 06:45. */
    @Test
    void earlyVisitorsHearWhenTheSunRises() {
        world.sightsVisit = new VisitInfo(0, Source.CHECKED, "sunrise-sunset", 60, null, null, List.of());
        TripPlan plan = plan(Pace.MODERATE);

        assertThat(change(plan, SECOND, List.of(sight(1, "06:55", null))).warnings())
                .noneMatch(warning -> warning.startsWith("Day 2"));
        assertThat(change(plan, SECOND, List.of(sight(1, "06:00", null))).warnings())
                .anyMatch(warning -> warning.startsWith("Day 2: SIGHTS 1 is not open all the time you want to be there. "
                        + "Open sunrise to sunset. The sun rises at about 06:4"));
    }

    @Test
    void aDayThatDoesNotWorkIsNotSaved() {
        TripPlan plan = plan(Pace.MODERATE);

        assertThatThrownBy(() -> change(plan, LAST, List.of(sight(1, "20:00", null))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("Day 6: SIGHTS 1 does not fit, because you have to be ready to leave at");
        assertThatThrownBy(() -> change(plan, SECOND, List.of(event("Wedding", "20:00", 300))))
                .hasMessageStartingWith("Day 2: Wedding does not fit, because it would end after midnight.");
    }

    @Test
    void whatNoLongerFitsAfterAnotherTrainIsExplained() {
        TripPlan plan = change(plan(Pace.MODERATE), START, List.of(sight(1, "15:30", null)));
        String train = world.assembler().options(plan).outbound().stream().flatMap(option -> option.fares().stream())
                .filter(fare -> fare.key().startsWith("TRAIN")).findFirst().orElseThrow().key();
        Choices old = plan.request().choices();

        TripPlan later = world.assembler().choose(plan, new Choices(train, null, null, null, null, null, old.days()));

        assertThat(later.warnings()).anyMatch(warning -> warning.startsWith(
                "Day 1: SIGHTS 1 does not fit, because you are still on the way."));
        // It comes back with the flight.
        assertThat(titles(world.assembler().choose(later, old), START)).contains("SIGHTS 1");
    }

    @Test
    void aSightThatIsGoneIsExplained() {
        TripPlan changed = change(plan(Pace.MODERATE), SECOND,
                List.of(new Stop(Kind.VISIT, "gone", "Old Fort", null, null), sight(1, null, null)));

        assertThat(titles(changed, SECOND)).containsExactly("SIGHTS 1");
        assertThat(changed.warnings()).contains("Day 2: we could not find Old Fort any more, so it is not in this plan.");
    }

    @Test
    void ownFoodAndCabsStayOutOfOwnDays() {
        TripPlan plan = plan(Pace.MODERATE);
        TripPlan changed = world.assembler().choose(plan,
                new Choices(null, null, null, null, null, List.of(Skip.CABS, Skip.FOOD), daysOf(plan)));

        assertThat(changed.costs().get(Category.FOOD)).isZero();
        assertThat(items(changed, SECOND)).extracting(Item::type).doesNotContain(ItemType.CAB)
                .contains(ItemType.VISIT);
        assertThat(titles(changed, SECOND)).contains("Time for lunch").noneMatch(title -> title.contains("Dinner"));
    }

    @Test
    void listsWhatCanBeAdded() {
        world.famousSight = new Point(FakeTravel.KOCHI.latitude() + 0.02, FakeTravel.KOCHI.longitude());
        world.famousVisit = new VisitInfo(50, Source.CHECKED, "Mo-We,Fr-Su 10:00-17:00", 60, null, null, List.of());

        TripPlaces places = world.assembler().places(plan(Pace.MODERATE));

        SightOption palace = places.sights().getFirst();
        assertThat(palace.name()).isEqualTo("Famous Palace");
        assertThat(palace.kinds()).containsExactly(PlaceKind.SIGHTS);
        assertThat(palace.closedOn()).containsExactly(SECOND);
        assertThat(palace.note()).isEqualTo("Entry ₹50 a person. Open 10:00 to 17:00, closed on Thursdays.");
        assertThat(places.sights()).extracting(SightOption::id).doesNotHaveDuplicates();
        assertThat(places.restaurants()).hasSize(12);
    }

    @Test
    void anotherTownHasOtherDays() {
        TripPlan plan = change(plan(Pace.MODERATE), SECOND, List.of());

        assertThat(plan.request().withDestination("Puri").choices().days()).isEmpty();
    }

    @Test
    void ownDaysAreKeptWithThePlan() {
        JsonMapper json = new JsonMapper();
        TripPlan plan = change(plan(Pace.MODERATE), SECOND, List.of(sight(1, "06:15", 45), event("Tea", null, null)));

        assertThat(json.readValue(json.writeValueAsString(plan), TripPlan.class).request()).isEqualTo(plan.request());
    }
}
