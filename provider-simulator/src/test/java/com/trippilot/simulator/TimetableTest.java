package com.trippilot.simulator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.offset;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.trippilot.simulator.Timetable.Ride;
import com.trippilot.simulator.Timetable.Way;

/** Uses the real timetable, so that a mistake in the data is found too. */
class TimetableTest {

    private static final Timetable TIMETABLE = new Timetable();

    private static final double[] DELHI = {28.65, 77.22};
    private static final double[] KOLKATA = {22.57, 88.36};
    private static final double[] ROURKELA = {22.25, 84.88};
    private static final double[] DARJEELING = {27.04, 88.26};
    private static final double[] KORAPUT = {18.81, 82.71};
    private static final double[] JAISALMER = {26.91, 70.91};
    private static final double[] LEH = {34.15, 77.58};

    private static List<Way> search(double[] from, double[] to) {
        return TIMETABLE.search(from[0], from[1], to[0], to[1]);
    }

    private static Ride ride(List<Way> ways, String number) {
        return ways.stream().map(way -> way.rides().getFirst())
                .filter(ride -> ride.train().number().equals(number)).findFirst().orElseThrow();
    }

    @Test
    void knowsTheRajdhaniToKolkata() {
        Ride rajdhani = ride(search(DELHI, KOLKATA), "12302");

        assertThat(rajdhani.train().name()).isEqualTo("New Delhi - Howrah Rajdhani Express");
        assertThat(TIMETABLE.start(rajdhani).name()).isEqualTo("New Delhi");
        assertThat(TIMETABLE.end(rajdhani).name()).isEqualTo("Howrah (Kolkata)");
        assertThat(rajdhani.leaves()).isEqualTo(17 * 60);
        assertThat(rajdhani.arrives()).isEqualTo(9 * 60 + 55);
        assertThat(rajdhani.kilometres()).isBetween(1400, 1500);
        assertThat(rajdhani.train().classes()).containsExactly("1A", "2A", "3A");
    }

    @Test
    void thereAreCheapTrainsToo() {
        List<Way> ways = search(DELHI, KOLKATA);

        assertThat(ways).hasSizeLessThanOrEqualTo(8);
        assertThat(ways.stream().filter(way -> way.classes().contains("SL"))).hasSizeGreaterThanOrEqualTo(3);
        assertThat(ways).extracting(way -> way.rides().getFirst().leaves()).doesNotHaveDuplicates();
    }

    @Test
    void changesWhereThereIsNoDirectTrain() {
        List<Way> ways = search(ROURKELA, DARJEELING);

        assertThat(ways).isNotEmpty().allSatisfy(way -> {
            assertThat(way.rides()).hasSize(2);
            assertThat(way.waitMinutes()).isBetween(90, 600);
            assertThat(way.minutes()).isEqualTo(
                    way.rides().getFirst().minutes() + way.waitMinutes() + way.rides().getLast().minutes());
            assertThat(way.classes()).isNotEmpty();
        });
        assertThat(ways).extracting(way -> way.rides().getLast().train().number()).doesNotHaveDuplicates();
    }

    @Test
    void leavesTimeToGetToAnotherStationOfTheSameCity() {
        Way way = search(KORAPUT, JAISALMER).getFirst();

        assertThat(TIMETABLE.end(way.rides().getFirst()).name()).isEqualTo("Agra Cantt");
        assertThat(TIMETABLE.start(way.rides().getLast()).name()).isEqualTo("Agra Fort");
        assertThat(way.waitMinutes()).isGreaterThanOrEqualTo(240);
    }

    @Test
    void goesToTheTownItselfAndNotToASmallStationFarAway() {
        List<Way> ways = search(new double[] {12.97, 77.59}, new double[] {15.49, 73.83});

        // Trains to Goa stop at Castle Rock first, 55 km before.
        assertThat(ways).extracting(way -> TIMETABLE.end(way.rides().getLast()).name()).contains("Vasco Da Gama")
                .doesNotContain("Castle Rock");
        assertThat(ways.getFirst().isDaily()).isTrue();
    }

    @Test
    void doesNotInventARailwayInTheMountains() {
        assertThat(search(DELHI, LEH)).isEmpty();
        assertThat(search(DELHI, new double[] {28.63, 77.30})).isEmpty();
    }

    @ParameterizedTest(name = "{0} {1} km {2}: ₹{3}")
    @CsvSource({
        // Real fares of 2026, see docs/prices.md
        "Exp, SL, 532, 360", "Exp, 3A, 532, 925", "Exp, SL, 998, 540", "Exp, 3A, 998, 1390", "Exp, 3A, 1685, 1905",
        "Exp, 2A, 1685, 2715", "Raj, 3A, 1447, 3065"})
    void faresAreCloseToTheRealOnes(String type, String travelClass, double kilometres, double real) {
        Prices.Range fare = Prices.train(type, travelClass, kilometres);

        assertThat(fare.usual()).isCloseTo(real, offset(real * 0.02));
        assertThat(real).isBetween(fare.low(), fare.high());
    }

    @Test
    void onlySaysTheClassOfAHotelIfTheNameTellsIt() {
        assertThat(Prices.levelOf("Taj Malabar Resort & Spa")).contains(Prices.Level.PREMIUM);
        assertThat(Prices.levelOf("Shanti Guest House")).contains(Prices.Level.BUDGET);
        assertThat(Prices.levelOf("Palace View Lodge")).contains(Prices.Level.BUDGET);
        assertThat(Prices.levelOf("Hotel Sea Pearl")).isEmpty();
        assertThat(Prices.levelOf("Hotel Sea Pearl", 3.0)).contains(Prices.Level.STANDARD);
        assertThat(Prices.levelOf("Hotel Sea Pearl", 5.0)).contains(Prices.Level.PREMIUM);
        assertThat(Prices.levelOf("Hotel Sea Pearl", null)).isEmpty();
    }
}
