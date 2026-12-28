package com.trippilot.places;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.trippilot.places.VisitInfo.Source;

import tools.jackson.databind.json.JsonMapper;

/** The facts that were looked up by hand: entry fees, opening hours and seasons. */
class SightInfoTest {

    private static final LocalDate IN_JANUARY = LocalDate.of(2027, 1, 20);

    private final JsonMapper json = new JsonMapper();
    private final VisitGuide guide = new VisitGuide(json);
    private final Seasons seasons = new Seasons(json);
    private final PlaceProvider places = new SightInfoProvider(new BuiltInPlaceProvider(json), guide);

    private Place sight(String town, String name) {
        return places.findNearby(places.findLocations(town).getFirst().point(), PlaceKind.SIGHTS, 40).stream()
                .filter(place -> place.name().equals(name)).findFirst().orElseThrow();
    }

    @Test
    void everyFactIsReadableAndSaysWhereItComesFrom() {
        assertThat(guide.sights()).hasSizeGreaterThan(100).allSatisfy(sight -> {
            assertThat(sight.hours() == null || OpeningHours.parse(sight.hours()).isPresent()).as(sight.name()).isTrue();
            assertThat(Boolean.TRUE.equals(sight.usual()) || sight.source().startsWith("https://"))
                    .as(sight.name()).isTrue();
            assertThat(sight.lat()).as(sight.name()).isBetween(6.0, 36.0);
            assertThat(sight.lon()).as(sight.name()).isBetween(68.0, 98.0);
        });
    }

    @Test
    void knowsFeesAndClosedDays() {
        assertThat(sight("Agra", "Taj Mahal").visit().describe(IN_JANUARY, false)).isEqualTo(
                "Entry ₹250 a person. Open sunrise to sunset, closed on Fridays. The ticket includes ₹200 for the main tomb.");
        assertThat(sight("Jaipur", "Amber Fort").visit().fee()).isEqualTo(200);
        assertThat(sight("Goa", "Calangute Beach").visit()).isEqualTo(VisitInfo.USUALLY_FREE);
        assertThat(sight("Udaipur", "Shilpgram").visit()).isNull();
    }

    @Test
    void aSpecialTicketReplacesTheNormalOneForSomeWeeks() {
        VisitInfo redFort = sight("Delhi", "Red Fort").visit();

        assertThat(redFort.on(IN_JANUARY).fee()).isEqualTo(100);
        assertThat(redFort.on(IN_JANUARY).ticket()).isEqualTo("India Biennale day pass");
        assertThat(redFort.on(LocalDate.of(2027, 3, 21)).fee()).isEqualTo(100);
        assertThat(redFort.on(LocalDate.of(2027, 3, 22)).fee()).isEqualTo(50);
    }

    @ParameterizedTest
    @CsvSource({"Taj Mahal, 27.1751, 78.0421, true", "Taj Mahal Garden Hotel, 27.1751, 78.0421, true",
            "Taj Mahal, 12.97, 77.59, false", "Mosque, 27.1751, 78.0421, false"})
    void factsBelongToOnePlace(String name, double latitude, double longitude, boolean isKnown) {
        Place place = guide.describe(new Place("1", name, "", latitude, longitude, "test"));
        assertThat(place.visit() != null && place.visit().source() == Source.CHECKED).isEqualTo(isKnown);
    }

    @Test
    void partsOfASightAreNoVisitOfTheirOwn() {
        assertThat(guide.isPartOfAnother(new Place("1", "Iron Pillar", "", 28.5246, 77.1851, "OpenStreetMap"))).isTrue();
        assertThat(guide.isPartOfAnother(new Place("2", "Qutub Minar", "", 28.5245, 77.1855, "OpenStreetMap"))).isFalse();
        assertThat(guide.isPartOfAnother(new Place("3", "Lodhi Garden", "", 28.5931, 77.2197, "OpenStreetMap"))).isFalse();
    }

    @Test
    void doesNotPromiseWhatOnlyTheMapSays() {
        assertThat(new VisitInfo(15, Source.MAP, "Tu-Su 10:00-17:00", null, null, null, null).describe(IN_JANUARY, false))
                .isEqualTo("Entry about ₹15 a person. Open 10:00 to 17:00, closed on Mondays according to the map.");
    }

    @Test
    void survivesTheCache() {
        Place tajMahal = sight("Agra", "Taj Mahal");
        assertThat(json.readValue(json.writeValueAsString(tajMahal), Place.class)).isEqualTo(tajMahal);
        assertThat(json.readValue("""
                {"id":"1","name":"Old","address":"","latitude":1.0,"longitude":2.0,"source":"test"}""", Place.class)
                .visit()).isNull();
    }

    @ParameterizedTest
    @CsvSource({"2027-01-10, 2027-01-14, true", "2027-06-10, 2027-06-14, false", "2027-04-16, 2027-04-22, false",
            "2026-12-30, 2027-01-03, true"})
    void kedarnathIsClosedInWinter(LocalDate from, LocalDate to, boolean isClosed) {
        Point kedarnath = new Point(30.735, 79.067);
        assertThat(seasons.whyClosed(kedarnath, from, to).isPresent()).isEqualTo(isClosed);
        assertThat(seasons.whyClosed(new Point(26.91, 75.79), from, to)).isEmpty();
    }

    @Test
    void tellsWhatIsDifferentInTheseWeeks() {
        Point goa = places.findLocations("Goa").getFirst().point();
        assertThat(seasons.tips(goa, LocalDate.of(2027, 7, 1), LocalDate.of(2027, 7, 4)))
                .singleElement().asString().contains("monsoon in Goa");
        assertThat(seasons.tips(goa, IN_JANUARY, IN_JANUARY.plusDays(3))).isEqualTo(List.of());
    }
}
