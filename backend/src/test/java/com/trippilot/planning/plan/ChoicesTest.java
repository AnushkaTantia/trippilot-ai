package com.trippilot.planning.plan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.trippilot.planning.plan.Choices.Skip;
import com.trippilot.planning.plan.PlanRequest.Comfort;
import com.trippilot.planning.plan.PlanRequest.Transport;
import com.trippilot.planning.plan.TripOptions.Fare;
import com.trippilot.planning.plan.TripOptions.HotelOption;
import com.trippilot.planning.plan.TripOptions.JourneyOption;
import com.trippilot.planning.plan.TripPlan.Category;
import com.trippilot.planning.plan.TripPlan.Item;
import com.trippilot.planning.plan.TripPlan.ItemType;
import com.trippilot.travel.OfferType;
import com.trippilot.travel.PriceRange;
import com.trippilot.travel.TrainRide;

import tools.jackson.databind.json.JsonMapper;

/** People compare trains, flights and hotels, choose one, or leave out what they have already. */
class ChoicesTest {

    private static final LocalDate START = LocalDate.of(2027, 2, 10);
    private static final LocalDate END = START.plusDays(5);
    private static final String NOT_POSSIBLE = "no longer possible";

    private final FakeTravel world = new FakeTravel();

    private static PlanRequest request(Choices choices) {
        return new PlanRequest("Bhubaneswar", "Kochi", START, END, 2, null, Transport.FLIGHT, Comfort.STANDARD,
                null, null, null, null).withChoices(choices);
    }

    private TripPlan plan(Choices choices) {
        return world.assembler().assemble(request(choices));
    }

    private static Choices choose(String outbound, String inbound, String hotel) {
        return new Choices(outbound, inbound, hotel, null, null, null);
    }

    private static List<Item> items(TripPlan plan) {
        return plan.days().stream().flatMap(day -> day.items().stream()).toList();
    }

    private static List<Item> items(TripPlan plan, ItemType type) {
        return items(plan).stream().filter(item -> item.type() == type).toList();
    }

    private static List<Fare> fares(List<JourneyOption> options) {
        return options.stream().flatMap(option -> option.fares().stream()).toList();
    }

    private static Fare fare(List<JourneyOption> options, String name) {
        return fares(options).stream().filter(fare -> fare.name().startsWith(name)).findFirst().orElseThrow();
    }

    @Test
    void listsEveryTrainAndFlightWithItsClasses() {
        TripPlan plan = plan(null);
        TripOptions options = world.assembler().options(plan);

        assertThat(options.outbound()).extracting(JourneyOption::type)
                .containsExactlyInAnyOrder(OfferType.FLIGHT, OfferType.TRAIN);
        JourneyOption train = options.outbound().stream()
                .filter(option -> option.type() == OfferType.TRAIN).findFirst().orElseThrow();
        assertThat(train.fares()).extracting(Fare::name).containsExactly("Sleeper (SL)", "AC 3 Tier (3A)");
        assertThat(train.fares()).extracting(Fare::price)
                .containsExactly(new BigDecimal("1800.00"), new BigDecimal("4600.00"));
        assertThat(train.minutes()).isEqualTo(30 * 60);
        assertThat(train.doorToDoorMinutes()).isGreaterThan(train.minutes() + 45);
        assertThat(train.priceUrl()).isNull();
        assertThat(train.trains()).extracting(TrainRide::number).containsExactly("12345");
        assertThat(train.isDirect()).isTrue();
        assertThat(train.fares().getLast().range()).isEqualTo(PriceRange.of(3680, 6900));
        assertThat(options.inbound()).extracting(JourneyOption::departure)
                .allMatch(departure -> departure.toLocalDate().isAfter(START));
    }

    @Test
    void whatIsInThePlanComesFirst() {
        TripPlan plan = plan(null);
        TripOptions options = world.assembler().options(plan);

        assertThat(fares(options.outbound()).stream().filter(Fare::chosen)).hasSize(1);
        assertThat(fares(options.inbound()).stream().filter(Fare::chosen)).hasSize(1);
        assertThat(options.outbound().getFirst().type()).isEqualTo(OfferType.FLIGHT);
        assertThat(options.outbound().getFirst().departure())
                .isEqualTo(items(plan, ItemType.TRAVEL).getFirst().start());
        assertThat(options.outbound().getFirst().priceUrl()).contains("google.com/travel/flights", "2027-02-10");
        assertThat(options.hotels().getFirst().chosen()).isTrue();
        assertThat(options.hotels().stream().filter(HotelOption::chosen)).hasSize(1);
    }

    @Test
    void theChosenTrainReplacesTheFlightThere() {
        String train = fare(world.assembler().options(plan(null)).outbound(), "AC 3").key();

        TripPlan plan = plan(choose(train, null, null));

        List<Item> journeys = items(plan, ItemType.TRAVEL);
        assertThat(journeys).extracting(item -> item.offer().type()).containsExactly(OfferType.TRAIN, OfferType.FLIGHT);
        assertThat(journeys.getFirst().cost()).isEqualByComparingTo("4600");
        assertThat(journeys.getFirst().note()).startsWith("12345 Test Express. AC 3 Tier (3A). Arrives about Thu 11 Feb")
                .endsWith("Usually ₹3,700 to ₹6,900");
        assertThat(plan.warnings()).anyMatch(warning -> warning.contains("older timetable"));
        assertThat(plan(null).warnings()).noneMatch(warning -> warning.contains("older timetable"));
        assertThat(items(plan, ItemType.STAY).getFirst().start().toLocalDate()).isEqualTo(START.plusDays(1));
        assertThat(plan.warnings()).noneMatch(warning -> warning.contains(NOT_POSSIBLE));

        Fare chosen = fare(world.assembler().options(plan).outbound(), "AC 3");
        assertThat(chosen.chosen()).isTrue();
        assertThat(chosen.key()).isEqualTo(train);
    }

    @Test
    void sleeperClassCanBeChosenInAComfortableTrip() {
        String sleeper = fare(world.assembler().options(plan(null)).inbound(), "Sleeper").key();

        assertThat(items(plan(choose(null, sleeper, null)), ItemType.TRAVEL).getLast().cost())
                .isEqualByComparingTo("1800");
    }

    @Test
    void theChosenHotelReplacesTheOther() {
        TripOptions options = world.assembler().options(plan(null));
        HotelOption luxury = options.hotels().stream()
                .filter(hotel -> hotel.comfort() == Comfort.PREMIUM).findFirst().orElseThrow();
        assertThat(luxury.price()).isEqualByComparingTo(
                luxury.perNight().multiply(BigDecimal.valueOf(luxury.nights())));

        TripPlan plan = plan(choose(null, null, luxury.id()));

        assertThat(items(plan, ItemType.STAY).getFirst().place().id()).isEqualTo(luxury.id());
        assertThat(plan.costs().get(Category.STAY)).isEqualByComparingTo(luxury.price());
        assertThat(world.assembler().options(plan).hotels().getFirst().id()).isEqualTo(luxury.id());
    }

    @Test
    void saysSoWhenAChoiceIsGone() {
        TripPlan plan = plan(choose("TRAIN|2027-02-10T03:00|First", null, "closed-hotel"));

        assertThat(items(plan, ItemType.TRAVEL)).hasSize(2);
        assertThat(items(plan, ItemType.STAY)).hasSize(1);
        assertThat(plan.warnings()).filteredOn(warning -> warning.contains(NOT_POSSIBLE)).hasSize(1);
    }

    @Test
    void anOwnCarCostsNothingAndSetsTheTimes() {
        LocalDateTime arrive = START.atTime(16, 0);
        LocalDateTime leave = END.atTime(11, 0);

        TripPlan plan = plan(new Choices("OWN", "OWN", null, arrive, leave, List.of(Skip.CABS)));

        assertThat(items(plan, ItemType.CAB)).isEmpty();
        assertThat(items(plan, ItemType.TRAVEL)).extracting(Item::start).containsExactly(arrive, leave);
        assertThat(items(plan, ItemType.TRAVEL)).allMatch(item -> item.offer() == null && item.end() == null);
        assertThat(items(plan)).filteredOn(item -> item.type() == ItemType.VISIT).isNotEmpty()
                .allMatch(item -> item.start().isAfter(arrive) && item.end().isBefore(leave));
        assertThat(plan.costs().getOrDefault(Category.TRANSPORT, BigDecimal.ZERO)).isZero();
        assertThat(plan.costs()).doesNotContainKey(Category.LOCAL_TRAVEL);
        assertThat(plan.warnings()).contains("You take care of this yourself, so it is not in the costs: "
                + "the way there, the way back, cabs.");
    }

    @Test
    void withoutOtherTimesPeopleArriveAtNoon() {
        TripPlan plan = plan(choose("OWN", null, null));

        assertThat(items(plan).getFirst().start()).isEqualTo(START.atTime(12, 0));
        assertThat(items(plan).getLast().title()).isEqualTo("Cab home");
    }

    @Test
    void peopleWhoStayWithFamilyPayNoHotel() {
        TripPlan plan = plan(choose(null, null, "OWN"));

        Item stay = items(plan, ItemType.STAY).getFirst();
        assertThat(stay.offer()).isNull();
        assertThat(stay.place()).isNull();
        assertThat(plan.costs().get(Category.STAY)).isZero();
        assertThat(items(plan, ItemType.VISIT)).isNotEmpty();
        assertThat(items(plan)).extracting(Item::title).noneMatch(title -> title.contains("your hotel"));
        assertThat(world.assembler().options(plan).hotels()).isNotEmpty().noneMatch(HotelOption::chosen);
    }

    @Test
    void foodAndCabsCanBeLeftOut() {
        TripPlan plan = plan(new Choices(null, null, null, null, null, List.of(Skip.FOOD, Skip.CABS)));

        assertThat(plan.costs().getOrDefault(Category.FOOD, BigDecimal.ZERO)).isZero();
        assertThat(items(plan, ItemType.CAB)).isNotEmpty()
                .allMatch(item -> item.offer() == null && item.title().startsWith("Go "));
        assertThat(items(plan, ItemType.MEAL)).allMatch(item -> item.offer() == null);
        assertThat(items(plan, ItemType.VISIT)).isNotEmpty();
    }

    @Test
    void ownTimesHaveToFitTheTrip() {
        assertThatThrownBy(() -> plan(new Choices("OWN", null, null, START.minusDays(1).atTime(9, 0), null, null)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("between 10 Feb and 15 Feb");
        assertThatThrownBy(() -> plan(new Choices("OWN", "OWN", null, END.atTime(9, 0), END.atTime(18, 0), null)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("at least one night");
    }

    @Test
    void anotherTownNeedsNewChoicesButKeepsTheCar() {
        Choices choices = request(new Choices("OWN", null, "hotel-1", null, null, List.of(Skip.CABS)))
                .withDestination("Puri").choices();

        assertThat(choices).isEqualTo(new Choices(null, null, null, null, null, List.of(Skip.CABS)));
    }

    @Test
    void readsPlansFromBeforeThereWereChoices() {
        PlanRequest old = new JsonMapper().readValue("""
                {"origin":"Bhubaneswar","destination":"Kochi","startDate":"2027-02-10","endDate":"2027-02-15",
                 "travelers":2}""", PlanRequest.class);

        assertThat(old.choices()).isEqualTo(Choices.NONE);
    }

    @Test
    void choicesAreKeptWithThePlan() {
        JsonMapper json = new JsonMapper();
        TripPlan plan = plan(new Choices("OWN", null, "HOTEL-1", START.atTime(9, 30), null, List.of(Skip.FOOD)));

        assertThat(json.readValue(json.writeValueAsString(plan), TripPlan.class).request()).isEqualTo(plan.request());
    }
}
