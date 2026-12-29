package com.trippilot.simulator;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * What things usually cost in India, for one person, one room or one car. These are not offers: every price comes with
 * a low and a high end. The sources are in docs/prices.md. Look at them again every six months.
 */
final class Prices {

    /** When the sources were read. */
    static final String AS_OF = "2026-12";

    record Range(double usual, double low, double high) {

        private static Range of(double usual, double low, double high) {
            double rounded = Math.round(usual / 10) * 10;
            return new Range(rounded, rounded * low, rounded * high);
        }

        Range times(double factor) {
            return new Range(usual * factor, low * factor, high * factor);
        }

        Range plus(Range other) {
            return new Range(usual + other.usual, low + other.low, high + other.high);
        }
    }

    enum Level { BUDGET, STANDARD, PREMIUM }

    static final Map<String, String> TRAIN_CLASSES = Map.of("SL", "Sleeper (SL)", "3A", "AC 3 Tier (3A)",
            "2A", "AC 2 Tier (2A)", "1A", "AC First Class (1A)", "CC", "AC Chair Car (CC)", "EC", "Executive Chair (EC)",
            "FC", "First Class (FC)");

    /** Kilometres and rupees on a Mail or Express train. The longer the way, the less each kilometre costs. */
    private static final double[][] SLEEPER = {{200, 190}, {532, 360}, {998, 540}, {1685, 750}, {3000, 1080}};
    private static final double[][] AC_3_TIER = {{300, 590}, {532, 925}, {998, 1390}, {1685, 1905}, {3000, 2720}};
    private static final double AC_2_TIER = 1.425;
    private static final double AC_FIRST = 2.4;
    private static final double SHORTEST_PREMIUM_KM = 300;
    private static final double SCENIC_TRAIN = 600;
    /** For one person in a normal restaurant */
    static final double MEAL = 400;

    private static final Pattern LUXURY = names("taj", "oberoi", "leela", "itc", "marriott", "hyatt", "hilton",
            "sheraton", "westin", "radisson", "novotel", "le m[eé]ridien", "ritz", "four seasons", "st\\.? regis",
            "crowne plaza", "fairmont", "raffles", "intercontinental", "trident", "vivanta", "jw", "pullman", "sofitel",
            "shangri-la", "palace", "luxury");
    private static final Pattern SIMPLE = names("guest ?house", "lodge", "lodging", "hostel", "dharams?h?ala",
            "homestay", "home stay", "oyo", "zostel", "backpackers?", "ashram", "dormitory", "youth", "tourist home",
            "rest ?house", "bhavan", "sadan", "nivas", "paying guest", "camp");

    private Prices() { }

    /** Of a train of this type, as the open timetable calls it. */
    static Range train(String type, String travelClass, double kilometres) {
        double premiumKm = Math.max(kilometres, SHORTEST_PREMIUM_KM);
        return switch (type) {
            // These get more expensive as they fill up.
            case "Raj", "Drnt" -> Range.of(30 + premiumKm * switch (travelClass) {
                case "1A" -> 3.53;
                case "2A" -> 2.85;
                case "3A" -> 2.10;
                case "CC", "EC" -> 1.75;
                default -> 1.00;
            }, 0.93, 1.45);
            case "Shtb" -> Range.of((90 + Math.max(kilometres, 150) * 1.9) * (travelClass.equals("EC") ? 2 : 1),
                    0.93, 1.45);
            case "Toy" -> Range.of(SCENIC_TRAIN, 0.5, 1.5);
            // The railway fixes these. More is only paid for tickets at the last minute.
            default -> Range.of(express(travelClass, kilometres), 0.93, 1.25);
        };
    }

    private static double express(String travelClass, double kilometres) {
        return switch (travelClass) {
            case "SL" -> between(SLEEPER, kilometres);
            case "2A" -> between(AC_3_TIER, kilometres) * AC_2_TIER;
            case "1A" -> between(AC_3_TIER, kilometres) * AC_FIRST;
            case "CC", "EC" -> 60 + Math.max(kilometres, 150) * 1.4;
            case "FC" -> SCENIC_TRAIN;
            default -> between(AC_3_TIER, kilometres);
        };
    }

    private static double between(double[][] table, double kilometres) {
        if (kilometres <= table[0][0]) {
            return table[0][1];
        }
        int next = 1;
        while (next < table.length - 1 && kilometres > table[next][0]) {
            next++;
        }
        double[] a = table[next - 1];
        double[] b = table[next];
        return a[1] + (kilometres - a[0]) * (b[1] - a[1]) / (b[0] - a[0]);
    }

    /** Follows the averages of the Ministry of Civil Aviation, which include tickets at the last minute. */
    static Range flight(double kilometres, boolean isDirect) {
        return Range.of((3750 + kilometres * 3.67) * (isDirect ? 1 : 1.15), 0.6, 1.5);
    }

    static Range bus(double kilometres, double ratePerKm, double minimum) {
        return Range.of(Math.max(minimum, kilometres * ratePerKm), 0.8, 1.4);
    }

    static Range cab(double baseFare, double ratePerKm, double kilometres) {
        return Range.of(baseFare + kilometres * ratePerKm, 0.85, 1.35);
    }

    /** All that can be known from the name. Empty for most hotels. */
    static Optional<Level> levelOf(String hotel) {
        String name = hotel.toLowerCase(Locale.ROOT);
        return SIMPLE.matcher(name).find() ? Optional.of(Level.BUDGET)
                : LUXURY.matcher(name).find() ? Optional.of(Level.PREMIUM) : Optional.empty();
    }

    /** Stars say more than a name. */
    static Optional<Level> levelOf(String hotel, Double stars) {
        return stars == null ? levelOf(hotel)
                : Optional.of(stars >= 4 ? Level.PREMIUM : stars >= 3 ? Level.STANDARD : Level.BUDGET);
    }

    /** A room for one night. Nobody knows the class of most hotels, so the range is wide. */
    static Range room(Level level) {
        return switch (level) {
            case BUDGET -> new Range(1200, 700, 2000);
            case STANDARD -> new Range(2800, 1500, 5000);
            case PREMIUM -> new Range(9500, 6000, 16000);
        };
    }

    private static Pattern names(String... words) {
        return Pattern.compile("\\b(" + String.join("|", List.of(words)) + ")\\b");
    }
}
