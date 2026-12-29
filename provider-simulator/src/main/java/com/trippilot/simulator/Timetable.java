package com.trippilot.simulator;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * Finds real long-distance trains. The names, numbers, stops and classes come from open data that was collected in
 * 2016, see timetable/README.md. It does not say on which days a train runs, and times may have changed since.
 */
@Component
class Timetable {

    record Station(String name, double latitude, double longitude) { }

    /** Times are minutes from midnight of the day on which the train starts, distances are from its first station. */
    record Train(String number, String name, String type, List<String> classes, int[] stations, int[] arrivals,
            int[] departures, int[] kilometres) {

        /** False if the name says that it is not. For all others nobody knows. */
        boolean isDaily() {
            return !name.toLowerCase(Locale.ROOT).contains("weekly");
        }
    }

    /** One train from one of its stops to a later one. */
    record Ride(Train train, int from, int to) {

        int minutes() {
            return train.arrivals()[to] - train.departures()[from];
        }

        int kilometres() {
            return train.kilometres()[to] - train.kilometres()[from];
        }

        /** Minutes after midnight */
        int leaves() {
            return train.departures()[from] % DAY;
        }

        int arrives() {
            return train.arrivals()[to] % DAY;
        }

        private int start() {
            return train.stations()[from];
        }

        private int end() {
            return train.stations()[to];
        }
    }

    /** One train, or two with a change. */
    record Way(List<Ride> rides, double score) {

        int waitMinutes() {
            return rides.size() == 1 ? 0 : changeTime(rides.getFirst(), rides.getLast());
        }

        int minutes() {
            return rides.stream().mapToInt(Ride::minutes).sum() + waitMinutes();
        }

        boolean isDaily() {
            return rides.stream().allMatch(ride -> ride.train().isDaily());
        }

        /** What every train on the way has. */
        List<String> classes() {
            return rides.getFirst().train().classes().stream()
                    .filter(rides.getLast().train().classes()::contains).toList();
        }
    }

    private static final int DAY = 24 * 60;
    /** How far people go to a station. The next step is only taken when there are few trains. */
    private static final double[] REACH_KM = {60, 150, 300};
    private static final int ENOUGH = 3;
    private static final int BEST = 5;
    private static final int BEST_WITH_SLEEPER = 3;
    /**
     * A kilometre to or from the station is worth as much as this many minutes on the train. Leaving the train far from
     * the town only to save an hour is no good idea, so it gets more after a while.
     */
    private static final double ACCESS_MINUTES = 4;
    private static final double FAR_ACCESS_MINUTES = 10;
    private static final double FAR_KM = 30;
    /** Stations where few trains stop are hard to reach and to find. */
    private static final int MAIN_STATION_TRAINS = 30;
    private static final int SHORTEST_CHANGE = 90;
    /** Big cities have several stations. Going from one to another takes time. */
    private static final double SAME_CITY_KM = 15;
    private static final int SHORTEST_CHANGE_ACROSS_CITY = 4 * 60;
    private static final int LONGEST_CHANGE = 10 * 60;
    private static final int CHANGE_PENALTY = 2 * 60;
    /** It probably does not run on the day of the trip. */
    private static final int WEEKLY_PENALTY = 6 * 60;
    private static final double SHORTEST_KM = 30;
    private static final double LONGEST_DETOUR = 1.8;

    private static final Comparator<Way> BEST_FIRST = Comparator.comparingDouble(Way::score)
            .thenComparing(way -> way.rides().getFirst().train().number());

    private final List<Station> stations = new ArrayList<>();
    private final List<Train> trains = new ArrayList<>();
    /** How many trains stop at each station */
    private final int[] stopping;

    Timetable() {
        Map<String, Integer> numbers = new HashMap<>();
        for (String line : lines("stations.csv")) {
            String[] parts = line.split(",");
            numbers.put(parts[0], stations.size());
            stations.add(new Station(parts[1], Double.parseDouble(parts[2]), Double.parseDouble(parts[3])));
        }
        for (String line : lines("trains.csv")) {
            trains.add(train(line.split(","), numbers));
        }
        stopping = new int[stations.size()];
        trains.forEach(train -> Arrays.stream(train.stations()).forEach(station -> stopping[station]++));
    }

    private static Train train(String[] parts, Map<String, Integer> numbers) {
        String[] stops = parts[4].split(" ");
        int[][] columns = new int[4][stops.length];
        for (int i = 0; i < stops.length; i++) {
            String[] stop = stops[i].split(":");
            columns[0][i] = numbers.get(stop[0]);
            for (int column = 1; column < columns.length; column++) {
                columns[column][i] = Integer.parseInt(stop[column]);
            }
        }
        return new Train(parts[0], parts[1], parts[2], List.of(parts[3].split(" ")), columns[0], columns[1],
                columns[2], columns[3]);
    }

    private static List<String> lines(String file) {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new ClassPathResource("timetable/" + file).getInputStream(), StandardCharsets.UTF_8))) {
            return reader.lines().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    Station start(Ride ride) {
        return stations.get(ride.start());
    }

    Station end(Ride ride) {
        return stations.get(ride.end());
    }

    /** The best ways first. Empty if there is no railway anywhere near, or if the towns are next to each other. */
    List<Way> search(double fromLat, double fromLon, double toLat, double toLon) {
        double direct = Hub.distanceKm(fromLat, fromLon, toLat, toLon);
        if (direct < SHORTEST_KM) {
            return List.of();
        }
        List<Way> found = List.of();
        for (double reach : REACH_KM) {
            // Nobody travels half of the way by car to take a train for the rest.
            double limit = Math.min(reach, direct / 3);
            double[] fromCost = access(fromLat, fromLon, limit);
            double[] toCost = access(toLat, toLon, limit);
            found = direct(fromCost, toCost);
            if (found.isEmpty()) {
                found = withChange(fromCost, toCost, direct * LONGEST_DETOUR);
                if (!found.isEmpty()) {
                    break;
                }
            }
            if (found.size() >= ENOUGH) {
                break;
            }
        }
        return best(found);
    }

    /** What it takes to get to each station, in minutes. Endless if it is too far away. */
    private double[] access(double latitude, double longitude, double limit) {
        double[] cost = new double[stations.size()];
        for (int i = 0; i < cost.length; i++) {
            Station station = stations.get(i);
            double km = Hub.distanceKm(latitude, longitude, station.latitude(), station.longitude());
            cost[i] = km > limit ? Double.POSITIVE_INFINITY
                    : ACCESS_MINUTES * km + (FAR_ACCESS_MINUTES - ACCESS_MINUTES) * Math.max(0, km - FAR_KM)
                            + Math.max(0, MAIN_STATION_TRAINS - stopping[i]);
        }
        return cost;
    }

    private List<Way> direct(double[] fromCost, double[] toCost) {
        List<Way> found = new ArrayList<>();
        for (Train train : trains) {
            Way best = null;
            int start = -1;
            for (int stop = 0; stop < train.stations().length; stop++) {
                double way = toCost[train.stations()[stop]];
                if (start >= 0 && way < Double.POSITIVE_INFINITY) {
                    Ride ride = new Ride(train, start, stop);
                    double score = ride.minutes() + fromCost[ride.start()] + way + penalty(train);
                    if (best == null || score < best.score()) {
                        best = new Way(List.of(ride), score);
                    }
                }
                start = betterStart(train, start, stop, fromCost);
            }
            // The same town can be close to both ends of a short trip.
            if (best != null && best.rides().getFirst().kilometres() >= SHORTEST_KM) {
                found.add(best);
            }
        }
        return found;
    }

    /** A later stop saves time on the train, a nearer one saves the way to it. */
    private static int betterStart(Train train, int start, int stop, double[] fromCost) {
        double way = fromCost[train.stations()[stop]];
        if (way == Double.POSITIVE_INFINITY) {
            return start;
        }
        return start < 0 || way - train.departures()[stop]
                < fromCost[train.stations()[start]] - train.departures()[start] ? stop : start;
    }

    private List<Way> withChange(double[] fromCost, double[] toCost, double longestKm) {
        Map<Integer, List<Ride>> arriving = new HashMap<>();
        Map<Integer, List<Ride>> leaving = new HashMap<>();
        for (Train train : trains) {
            int start = -1;
            for (int stop = 0; stop < train.stations().length; stop++) {
                if (start >= 0) {
                    add(arriving, train.stations()[stop], new Ride(train, start, stop));
                }
                start = betterStart(train, start, stop, fromCost);
            }
            int end = -1;
            for (int stop = train.stations().length - 1; stop >= 0; stop--) {
                if (end >= 0) {
                    add(leaving, train.stations()[stop], new Ride(train, stop, end));
                }
                double way = toCost[train.stations()[stop]];
                if (way < Double.POSITIVE_INFINITY && (end < 0
                        || way + train.arrivals()[stop] < toCost[train.stations()[end]] + train.arrivals()[end])) {
                    end = stop;
                }
            }
        }

        List<Way> found = new ArrayList<>();
        arriving.forEach((station, firsts) -> leaving.forEach((next, seconds) -> {
            if (!isSameCity(station, next)) {
                return;
            }
            int shortest = station.equals(next) ? SHORTEST_CHANGE : SHORTEST_CHANGE_ACROSS_CITY;
            for (Ride second : seconds) {
                for (Ride first : firsts) {
                    int wait = changeTime(first, second);
                    if (wait < shortest || wait > LONGEST_CHANGE || first.train() == second.train()
                            || Math.min(first.kilometres(), second.kilometres()) < SHORTEST_KM
                            || first.kilometres() + second.kilometres() > longestKm) {
                        continue;
                    }
                    found.add(new Way(List.of(first, second), first.minutes() + wait + second.minutes()
                            + CHANGE_PENALTY + fromCost[first.start()] + toCost[second.end()]
                            + penalty(first.train()) + penalty(second.train())));
                }
            }
        }));
        return withoutRepeats(found);
    }

    /** The same two trains often meet at many stations, and one train can be reached with many others. */
    private static List<Way> withoutRepeats(List<Way> found) {
        found.sort(BEST_FIRST);
        Set<Train> firsts = new HashSet<>();
        Set<Train> seconds = new HashSet<>();
        List<Way> chosen = new ArrayList<>();
        for (Way way : found) {
            Train first = way.rides().getFirst().train();
            Train second = way.rides().getLast().train();
            if (!firsts.contains(first) && !seconds.contains(second) && !way.classes().isEmpty()) {
                firsts.add(first);
                seconds.add(second);
                chosen.add(way);
            }
        }
        return chosen;
    }

    private static void add(Map<Integer, List<Ride>> rides, int station, Ride ride) {
        rides.computeIfAbsent(station, key -> new ArrayList<>()).add(ride);
    }

    private boolean isSameCity(int a, int b) {
        Station first = stations.get(a);
        Station second = stations.get(b);
        return a == b || Math.min(stopping[a], stopping[b]) >= MAIN_STATION_TRAINS
                && Hub.distanceKm(first.latitude(), first.longitude(), second.latitude(), second.longitude())
                        <= SAME_CITY_KM;
    }

    private static int changeTime(Ride first, Ride second) {
        return Math.floorMod(second.leaves() - first.arrives(), DAY);
    }

    private static int penalty(Train train) {
        return train.isDaily() ? 0 : WEEKLY_PENALTY;
    }

    /** The fastest trains often have no cheap class, so some with beds for little money are always there. */
    private static List<Way> best(List<Way> found) {
        List<Way> daily = found.stream().filter(Way::isDaily).toList();
        List<Way> sorted = (daily.size() < ENOUGH ? found : daily).stream().sorted(BEST_FIRST).toList();
        List<Way> chosen = new ArrayList<>();
        Set<Integer> times = new HashSet<>();
        add(sorted, way -> true, BEST, chosen, times);
        add(sorted, way -> way.classes().contains("SL"), BEST_WITH_SLEEPER, chosen, times);
        return chosen;
    }

    private static void add(List<Way> sorted, Predicate<Way> wanted, int limit, List<Way> chosen, Set<Integer> times) {
        // Two trains at the same minute would look like one with two prices.
        sorted.stream().filter(wanted).filter(way -> times.add(way.rides().getFirst().leaves())).limit(limit)
                .forEach(chosen::add);
    }
}
