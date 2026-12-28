package com.trippilot.places;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.Month;
import java.time.MonthDay;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Reads the opening hours that OpenStreetMap uses, for example "Tu-Su 10:00-17:00" or "Apr-Jan 08:00-16:00;
 * Fr off". It knows the common part of that language. Of anything else it says nothing instead of guessing.
 */
public final class OpeningHours {

    /** The text says how the hours were given: "sunrise to sunset" is more honest than our guess of the time. */
    public record Period(LocalTime from, LocalTime to, String text) {

        /** The same hours with the real sunrise and sunset of a day. */
        public Period in(Daylight light) {
            return new Period(text.startsWith("sunrise") ? light.sunrise() : from,
                    text.endsWith("sunset") ? light.sunset() : to, text);
        }

        public boolean followsTheSun() {
            return text.contains("sun");
        }
    }

    private record Season(MonthDay from, MonthDay to) {
        boolean contains(LocalDate date) {
            MonthDay day = MonthDay.from(date);
            return from.isAfter(to) ? !day.isBefore(from) || !day.isAfter(to)
                    : !day.isBefore(from) && !day.isAfter(to);
        }
    }

    /** No seasons means the whole year. No periods means closed. */
    private record Rule(List<Season> seasons, Set<DayOfWeek> days, List<Period> periods) {
        boolean isFor(LocalDate date, DayOfWeek day) {
            return days.contains(day)
                    && (seasons.isEmpty() || seasons.stream().anyMatch(season -> season.contains(date)));
        }
    }

    private static final List<String> DAYS = List.of("mo", "tu", "we", "th", "fr", "sa", "su");
    private static final List<String> MONTHS = List.of("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug",
            "sep", "oct", "nov", "dec");
    private static final String DAY = "(?:mo|tu|we|th|fr|sa|su)";
    private static final String MONTH = "(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)(?: \\d{1,2}(?![\\d:]))?";
    private static final String TIME = "(?:\\d{1,2}:\\d{2}|sunrise|sunset)";
    private static final Pattern RULE = Pattern.compile(
            "(?<months>%1$s(?:-%1$s)?(?:,%1$s(?:-%1$s)?)*)? ?(?<days>%2$s(?:-%2$s)?(?:,%2$s(?:-%2$s)?)*)? ?(?<times>%3$s-%3$s(?:,%3$s-%3$s)*|24/7|off|closed)?"
                    .formatted(MONTH, DAY, TIME));
    private static final Period ALL_DAY = new Period(LocalTime.MIN, LocalTime.of(23, 59), "all day");

    private final List<Rule> rules;

    private OpeningHours(List<Rule> rules) {
        this.rules = rules;
    }

    public static Optional<OpeningHours> parse(String text) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }
        List<Rule> rules = new ArrayList<>();
        for (String part : text.toLowerCase(Locale.ROOT).split(";")) {
            String rule = part.replaceAll("\\s*([-,])\\s*", "$1").replaceAll("\\s+", " ")
                    // Nobody knows the public holidays of every state, so they are left out.
                    .replaceAll(",ph\\b|\\bph,", "").strip();
            if (rule.isEmpty() || rule.startsWith("ph")) {
                continue;
            }
            Matcher matcher = RULE.matcher(rule);
            if (!matcher.matches()) {
                return Optional.empty();
            }
            try {
                rules.add(new Rule(seasons(matcher.group("months")), days(matcher.group("days")),
                        periods(matcher.group("times"))));
            } catch (java.time.DateTimeException e) {
                return Optional.empty();
            }
        }
        return rules.isEmpty() ? Optional.empty() : Optional.of(new OpeningHours(rules));
    }

    private static List<Season> seasons(String months) {
        List<Season> seasons = new ArrayList<>();
        for (String range : months == null ? new String[0] : months.split(",")) {
            String[] ends = range.split("-");
            seasons.add(new Season(monthDay(ends[0], false), monthDay(ends[ends.length - 1], true)));
        }
        return seasons;
    }

    private static MonthDay monthDay(String text, boolean isEnd) {
        String[] parts = text.split(" ");
        Month month = Month.of(MONTHS.indexOf(parts[0]) + 1);
        return MonthDay.of(month, parts.length > 1 ? Integer.parseInt(parts[1]) : isEnd ? month.maxLength() : 1);
    }

    private static Set<DayOfWeek> days(String text) {
        if (text == null) {
            return EnumSet.allOf(DayOfWeek.class);
        }
        Set<DayOfWeek> days = EnumSet.noneOf(DayOfWeek.class);
        for (String range : text.split(",")) {
            String[] ends = range.split("-");
            DayOfWeek day = DayOfWeek.of(DAYS.indexOf(ends[0]) + 1);
            DayOfWeek last = DayOfWeek.of(DAYS.indexOf(ends[ends.length - 1]) + 1);
            days.add(day);
            while (day != last) {
                day = day.plus(1);
                days.add(day);
            }
        }
        return days;
    }

    private static List<Period> periods(String times) {
        if (times == null || times.equals("24/7")) {
            return List.of(ALL_DAY);
        }
        if (times.equals("off") || times.equals("closed")) {
            return List.of();
        }
        return Arrays.stream(times.split(",")).map(period -> {
            LocalTime from = time(period.split("-")[0]);
            LocalTime to = time(period.split("-")[1]);
            // "18:00-02:00" ends after midnight, when nobody goes sightseeing.
            return new Period(from, to.isAfter(from) ? to : ALL_DAY.to(), period.replace("-", " to "));
        }).toList();
    }

    /** The sun is a little later or earlier in places. These hours are light all over India, all year. */
    private static LocalTime time(String text) {
        return switch (text) {
            case "sunrise" -> LocalTime.of(7, 0);
            case "sunset" -> LocalTime.of(17, 30);
            default -> text.startsWith("24:") ? ALL_DAY.to()
                    : LocalTime.parse(text.length() == 4 ? "0" + text : text);
        };
    }

    /** When it is open on this day. An empty list means closed all day. */
    public List<Period> on(LocalDate date) {
        return on(date, date.getDayOfWeek());
    }

    private List<Period> on(LocalDate season, DayOfWeek day) {
        // A later rule replaces an earlier one.
        return rules.reversed().stream().filter(rule -> rule.isFor(season, day)).findFirst()
                .map(Rule::periods).orElse(List.of());
    }

    public boolean isOpen(LocalDate date) {
        return !on(date).isEmpty();
    }

    /** "Open 10:00 to 17:00, closed on Mondays". On a closed day, these are the hours of the next open one. */
    public String describe(LocalDate date) {
        List<Period> periods = date.datesUntil(date.plusWeeks(1)).map(this::on)
                .filter(hours -> !hours.isEmpty()).findFirst().orElse(List.of());
        if (periods.isEmpty()) {
            return "Closed at this time of the year";
        }
        String hours = periods.stream().map(Period::text).collect(Collectors.joining(" and "));
        String closed = Arrays.stream(DayOfWeek.values()).filter(day -> on(date, day).isEmpty())
                .map(day -> day.getDisplayName(TextStyle.FULL, Locale.ENGLISH) + "s")
                .collect(Collectors.joining(" and "));
        if (closed.isEmpty()) {
            return "Open " + hours;
        }
        return periods.contains(ALL_DAY) ? "Closed on " + closed : "Open " + hours + ", closed on " + closed;
    }
}
