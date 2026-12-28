package com.trippilot.planning.plan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.trippilot.places.Food;
import com.trippilot.places.Place;
import com.trippilot.places.Point;
import com.trippilot.places.VisitInfo;
import com.trippilot.places.Walk;
import com.trippilot.planning.plan.Needs.Walking;
import com.trippilot.planning.plan.PlanRequest.Pace;
import com.trippilot.planning.plan.PlanRequest.Transport;
import com.trippilot.planning.plan.TripPlan.Item;
import com.trippilot.planning.plan.TripPlan.ItemType;

import tools.jackson.databind.json.JsonMapper;

/** Children, older people, walking limits and food change the plan. */
class FamilyPlanTest {

    private static final LocalDate START = LocalDate.of(2027, 2, 10);

    private final FakeTravel world = new FakeTravel();

    private TripPlan plan(int travelers, Transport transport, List<Integer> childAges, int seniors, Walking walking,
            List<Food> food, String foodNote) {
        return world.assembler().assemble(new PlanRequest("Bhubaneswar", "Kochi", START, START.plusDays(5), travelers,
                null, transport, null, Pace.MODERATE, null, null, null,
                new Needs(childAges, seniors, walking, food, foodNote), null));
    }

    private TripPlan planWith(Needs needs) {
        return world.assembler().assemble(new PlanRequest("Bhubaneswar", "Kochi", START, START.plusDays(5), 2,
                null, Transport.FLIGHT, null, Pace.MODERATE, null, null, null, needs, null));
    }

    private void palaceWith(Integer fee, Walk walk, Integer freeUnder) {
        world.famousSight = new Point(FakeTravel.KOCHI.latitude() + 0.05, FakeTravel.KOCHI.longitude());
        world.famousVisit = new VisitInfo(fee, VisitInfo.Source.CHECKED, null, null, null, null, null, walk, freeUnder);
    }

    private static List<Item> items(TripPlan plan, ItemType type) {
        return plan.days().stream().flatMap(day -> day.items().stream()).filter(item -> item.type() == type).toList();
    }

    private static Item palace(TripPlan plan) {
        return items(plan, ItemType.VISIT).stream().filter(item -> item.title().equals("Famous Palace"))
                .findFirst().orElseThrow();
    }

    @ParameterizedTest
    @CsvSource({"15, 200, Children under 15 go in free", ", 300, Children under 5 go in free"})
    void childrenNeedNoTicketAtMonuments(Integer freeUnder, int cost, String note) {
        palaceWith(100, null, freeUnder);
        TripPlan plan = plan(4, Transport.FLIGHT, List.of(4, 9), 0, null, null, null);

        assertThat(palace(plan).cost()).isEqualByComparingTo(BigDecimal.valueOf(cost));
        assertThat(palace(plan).note()).contains(note);
    }

    @Test
    void daysWithSmallChildrenOrOlderPeopleAreCalm() {
        TripPlan normal = plan(3, Transport.FLIGHT, List.of(9), 0, null, null, null);
        assertThat(normal.days()).anyMatch(day -> visits(day) == 3);
        assertThat(normal.warnings()).noneMatch(note -> note.contains("calm"));

        for (TripPlan calm : List.of(plan(3, Transport.FLIGHT, List.of(3), 0, null, null, null),
                plan(3, Transport.FLIGHT, null, 1, null, null, null))) {
            assertThat(calm.days()).allMatch(day -> visits(day) <= 2);
            assertThat(calm.warnings()).anyMatch(note -> note.contains("kept the days calm"));
            assertThat(items(calm, ItemType.VISIT)).allMatch(item -> item.end().toLocalTime().isBefore(LocalTime.of(17, 30)));
            assertThat(items(calm, ItemType.MEAL)).anyMatch(item -> item.title().equals("Lunch nearby and a rest"));
        }
    }

    @Test
    void smallChildrenSleepAtNight() {
        world.earlyFlightPrice = 5500;

        assertThat(firstJourney(plan(3, Transport.FLIGHT, List.of(12), 0, null, null, null))).hasHour(5);
        assertThat(firstJourney(plan(3, Transport.FLIGHT, List.of(2), 0, null, null, null))).hasHour(10);
    }

    private static LocalDateTime firstJourney(TripPlan plan) {
        return items(plan, ItemType.TRAVEL).getFirst().start();
    }

    private static long visits(TripPlan.Day day) {
        return day.items().stream().filter(item -> item.type() == ItemType.VISIT).count();
    }

    @Test
    void childrenEatLess() {
        BigDecimal adults = plan(2, Transport.FLIGHT, null, 0, null, null, null).costs().get(TripPlan.Category.FOOD);
        BigDecimal withChild = plan(3, Transport.FLIGHT, List.of(8), 0, null, null, null)
                .costs().get(TripPlan.Category.FOOD);

        assertThat(withChild).isEqualByComparingTo(adults.multiply(new BigDecimal("1.25")));
    }

    @Test
    void sharedRoomNeedsAnExtraBed() {
        TripPlan plan = plan(4, Transport.FLIGHT, List.of(4, 9), 0, null, null, null);

        assertThat(items(plan, ItemType.STAY).getFirst().note()).contains("1 room");
        assertThat(plan.warnings()).anyMatch(note -> note.contains("extra bed"));
    }

    @ParameterizedTest
    @CsvSource({"NORMAL, HARD, true", "LITTLE, HARD, false", "LITTLE, STEPS, false", "WHEELCHAIR, STEPS, false",
            "WHEELCHAIR, STEP_FREE, true"})
    void leavesOutWhatIsTooHardToWalk(Walking walking, Walk walk, boolean isVisited) {
        palaceWith(100, walk, null);
        TripPlan plan = planWith(new Needs(null, null, walking, null, null));

        assertThat(items(plan, ItemType.VISIT).stream().anyMatch(item -> item.title().equals("Famous Palace")))
                .isEqualTo(isVisited);
        assertThat(plan.warnings().contains("Not in this plan because of the steps or the long walk: Famous Palace."))
                .isEqualTo(!isVisited);
    }

    @Test
    void doesNotPromiseThatAWheelchairGetsIn() {
        TripPlan plan = planWith(new Needs(null, null, Walking.WHEELCHAIR, null, null));

        assertThat(items(plan, ItemType.VISIT)).allMatch(item -> item.note().contains("Ask before you go"));
        assertThat(plan.warnings()).anyMatch(note -> note.contains("wheelchair help"))
                .anyMatch(note -> note.contains("bathroom without steps"));
    }

    @Test
    void aSightThatSomebodyAskedForStays() {
        palaceWith(100, Walk.HARD, null);
        TripPlan plan = world.assembler().assemble(new PlanRequest("Bhubaneswar", "Kochi", START, START.plusDays(5), 2,
                null, Transport.FLIGHT, null, null, null, List.of("famous"), null,
                new Needs(null, null, Walking.WHEELCHAIR, null, null), null));

        assertThat(palace(plan).note()).contains("long and steep");
    }

    @Test
    void findsRestaurantsWithTheRightFood() {
        world.restaurants = List.of(restaurant("Chicken Corner", null), restaurant("Family Dining", null),
                restaurant("Udupi Krishna", null), restaurant("Green Leaf", List.of(Food.VEGETARIAN)));
        List<Item> dinners = items(planWith(new Needs(null, null, null, List.of(Food.VEGETARIAN), "no nuts")),
                ItemType.MEAL).stream().filter(item -> item.title().startsWith("Dinner")).toList();

        assertThat(dinners).extracting(Item::title).startsWith("Dinner at Udupi Krishna", "Dinner at Green Leaf",
                "Dinner at Family Dining").doesNotContain("Dinner at Chicken Corner");
        assertThat(dinners).extracting(Item::note).satisfiesExactly(
                note -> assertThat(note).startsWith("Has vegetarian food, by its name. Tell them: no nuts."),
                note -> assertThat(note).startsWith("Has vegetarian food, according to the map."),
                note -> assertThat(note).startsWith("Ask for vegetarian food."),
                note -> assertThat(note).startsWith("Has"), note -> assertThat(note).startsWith("Has"));
    }

    @Test
    void jainFoodIsSomethingToAskFor() {
        world.restaurants = List.of(restaurant("Family Dining", null), restaurant("Pure Veg Bhojnalaya", null));
        Item dinner = items(planWith(new Needs(null, null, null, List.of(Food.VEGETARIAN, Food.JAIN), null)),
                ItemType.MEAL).stream().filter(item -> item.title().startsWith("Dinner")).findFirst().orElseThrow();

        assertThat(dinner.title()).isEqualTo("Dinner at Pure Veg Bhojnalaya");
        assertThat(dinner.note()).startsWith("Ask for Jain food, without onion and garlic.");
    }

    private static Place restaurant(String name, List<Food> serves) {
        return new Place(name, name, name, 9.96, 76.24, "test", null, serves);
    }

    @Test
    void tellsFamiliesWhatToDoWhenTheyBook() {
        assertThat(plan(5, Transport.TRAIN, List.of(3, 8), 1, null, null, null).warnings())
                .anyMatch(note -> note.contains("under 5 go by train for free"))
                .anyMatch(note -> note.contains("from 5 to 11 pay half"))
                .anyMatch(note -> note.contains("lower berth"));
        assertThat(plan(3, Transport.FLIGHT, List.of(1), 0, null, null, null).warnings())
                .anyMatch(note -> note.contains("fly on your lap"));
    }

    @Test
    void childrenDoNotTravelAlone() {
        assertThatThrownBy(() -> plan(2, null, List.of(9, 12), 0, null, null, null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("At least one adult");
        assertThatThrownBy(() -> plan(3, null, List.of(9), 3, null, null, null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("more people over 60");
    }

    @Test
    void readsPlansFromBeforeTheseQuestions() {
        PlanRequest old = new JsonMapper().readValue("""
                {"origin":"Puri","destination":"Kochi","startDate":"2027-02-10","endDate":"2027-02-12","travelers":2}""",
                PlanRequest.class);
        assertThat(old.needs()).isEqualTo(Needs.NONE);
        assertThat(old.withDestination("Goa").needs()).isSameAs(old.needs());
    }
}
