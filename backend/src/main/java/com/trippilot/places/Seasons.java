package com.trippilot.places;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.MonthDay;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import tools.jackson.databind.json.JsonMapper;

/** Weeks in which a place is closed, or different from what people expect. See places/seasons.json. */
@Component
public class Seasons {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("MM-dd");

    record Season(String place, double lat, double lon, double km, String from, String to, Boolean closed,
            Boolean roadsClosed, String tip) {

        private boolean isAt(Point point) {
            return point.distanceTo(new Point(lat, lon)) <= km;
        }

        private boolean contains(LocalDate date) {
            MonthDay first = MonthDay.parse(from, DAY);
            MonthDay last = MonthDay.parse(to, DAY);
            MonthDay day = MonthDay.from(date);
            return first.isAfter(last) ? !day.isBefore(first) || !day.isAfter(last)
                    : !day.isBefore(first) && !day.isAfter(last);
        }
    }

    record DataSet(LocalDate checked, List<Season> seasons) { }

    private final List<Season> seasons;

    public Seasons(JsonMapper json) {
        try (InputStream stream = new ClassPathResource("places/seasons.json").getInputStream()) {
            seasons = json.readValue(stream, DataSet.class).seasons();
        } catch (IOException e) {
            throw new IllegalStateException("Seasons could not be loaded", e);
        }
    }

    /** Why nobody can visit this place on any day of the trip. */
    public Optional<String> whyClosed(Point point, LocalDate from, LocalDate to) {
        return seasons.stream().filter(season -> Boolean.TRUE.equals(season.closed()) && season.isAt(point))
                .filter(season -> from.datesUntil(to.plusDays(1)).allMatch(season::contains))
                .map(Season::tip).findFirst();
    }

    /** Why nobody can go from one of these points to the other by road on this day. */
    public Optional<String> whyNoRoad(Point from, Point to, LocalDate date) {
        return seasons.stream().filter(season -> Boolean.TRUE.equals(season.roadsClosed()) && season.contains(date))
                .filter(season -> season.isAt(from) != season.isAt(to))
                .map(Season::tip).findFirst();
    }

    /**
     * Places that close for the winter lie at the end of a mountain valley. What looks near on the map is in
     * another valley, a day away by road.
     */
    public boolean isEndOfTheRoad(Point point) {
        return seasons.stream().anyMatch(season -> Boolean.TRUE.equals(season.closed()) && season.isAt(point));
    }

    /** What to know about these days. A trip that is only partly in a closed season gets the reason too. */
    public List<String> tips(Point point, LocalDate from, LocalDate to) {
        return seasons.stream().filter(season -> season.isAt(point))
                .filter(season -> from.datesUntil(to.plusDays(1)).anyMatch(season::contains))
                .map(Season::tip).toList();
    }
}
