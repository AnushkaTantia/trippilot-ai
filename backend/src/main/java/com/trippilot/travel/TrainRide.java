package com.trippilot.travel;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** One train that people sit in. A journey with a change has two. */
public record TrainRide(String number, String name, String from, String to, LocalDateTime departure,
        LocalDateTime arrival) {

    /** Empty for everything that is not a train, and for offers that were saved without this. */
    public static List<TrainRide> of(Map<?, ?> details) {
        return details.get("trains") instanceof List<?> trains ? trains.stream().map(Map.class::cast)
                .map(train -> new TrainRide(text(train, "number"), text(train, "name"), text(train, "from"),
                        text(train, "to"), LocalDateTime.parse(text(train, "departure")),
                        LocalDateTime.parse(text(train, "arrival")))).toList() : List.of();
    }

    private static String text(Map<?, ?> train, String key) {
        return String.valueOf(train.get(key));
    }

    /** "12627 Karnataka Express", or two of them and where to change. */
    public static String describe(List<TrainRide> trains) {
        String names = trains.stream().map(train -> train.number() + " " + train.name())
                .collect(Collectors.joining(", then "));
        if (trains.size() < 2) {
            return names;
        }
        TrainRide first = trains.getFirst();
        TrainRide second = trains.getLast();
        Duration wait = Duration.between(first.arrival(), second.departure());
        return "%s. Change %s, with %d h %d min between the trains".formatted(names,
                first.to().equals(second.from()) ? "at " + first.to()
                        : "from " + first.to() + " to " + second.from(), wait.toHours(), wait.toMinutesPart());
    }
}
