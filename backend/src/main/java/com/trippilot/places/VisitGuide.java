package com.trippilot.places;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;

import org.springframework.core.io.ClassPathResource;

import com.trippilot.places.VisitInfo.Notice;
import com.trippilot.places.VisitInfo.Source;

import tools.jackson.databind.json.JsonMapper;

/**
 * Entry fees and opening hours of well-known sights, looked up by hand in places/visits.json, with the
 * page they come from. Websites disagree about many fees, so doubtful ones are left out.
 */
class VisitGuide {

    private static final double DEFAULT_KM = 1.5;
    private static final double SAME_GROUNDS_KM = 0.3;

    record Sight(String name, List<String> names, double lat, double lon, Double km, Integer fee, Boolean usual,
            String hours, Integer minutes, String ticket, String tip, List<Notice> notices, Walk walk,
            Integer freeUnder, String source) {

        private boolean is(Place place) {
            return place.point().distanceTo(new Point(lat, lon)) <= (km == null ? DEFAULT_KM : km)
                    && Stream.concat(Stream.of(name), names == null ? Stream.of() : names.stream())
                            .anyMatch(place::isNamed);
        }

        private VisitInfo info() {
            return new VisitInfo(fee, Boolean.TRUE.equals(usual) ? Source.USUAL : Source.CHECKED, hours, minutes,
                    ticket, tip, notices, walk, freeUnder);
        }
    }

    record DataSet(LocalDate checked, List<Sight> sights) { }

    private final DataSet data;

    VisitGuide(JsonMapper json) {
        try (InputStream stream = new ClassPathResource("places/visits.json").getInputStream()) {
            data = json.readValue(stream, DataSet.class);
        } catch (IOException e) {
            throw new IllegalStateException("Entry fees could not be loaded", e);
        }
    }

    List<Sight> sights() {
        return data.sights();
    }

    /** The Iron Pillar needs no visit of its own: it stands in the Qutub Minar, and that ticket is enough. */
    boolean isPartOfAnother(Place place) {
        return data.sights().stream().noneMatch(sight -> sight.is(place))
                && data.sights().stream().anyMatch(sight -> sight.fee() != null && sight.fee() > 0
                        && place.point().distanceTo(new Point(sight.lat(), sight.lon())) <= SAME_GROUNDS_KM);
    }

    /** What we looked up ourselves is better than what the map says. */
    Place describe(Place place) {
        return data.sights().stream().filter(sight -> sight.is(place)).findFirst()
                .map(Sight::info).map(info -> place.with(info.walk() == null && place.visit() != null
                        ? info.with(place.visit().walk()) : info)).orElse(place);
    }
}
