package com.trippilot.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import com.trippilot.booking.OwnBookingService.Details;
import com.trippilot.booking.OwnBookingService.Site;
import com.trippilot.common.exception.ConflictException;
import com.trippilot.travel.OfferType;

class BookingSitesTest {

    private static final LocalDateTime START = LocalDateTime.of(2027, 2, 10, 9, 0);

    @Test
    void placeNamesCannotChangeTheLink() {
        for (Site site : BookingSites.forBooking(OfferType.HOTEL, place("Raj & Co? #1 <होटल>"), "Puri")) {
            URI link = URI.create(site.url());
            assertThat(link.getScheme()).isEqualTo("https");
            assertThat(link.getFragment()).isNull();
            assertThat(link.getQuery()).contains("Raj+&+Co?+#1+<होटल>,+Puri");
        }
    }

    @Test
    void longRidesAreOutstationCabs() {
        assertThat(BookingSites.forBooking(OfferType.CAB, ride(12), "Puri")).extracting(Site::name)
                .containsExactly("Uber", "Ola");
        assertThat(BookingSites.forBooking(OfferType.CAB, ride(140), "Puri")).extracting(Site::name)
                .containsExactly("Savaari");
    }

    @Test
    void demoBookingCanBeSwitchedOff() {
        CheckoutService checkouts = new CheckoutService(null, null, null, null, null, null, null, null, null, null, false);
        assertThatThrownBy(() -> checkouts.start("a@example.com", 1L, "key")).isInstanceOf(ConflictException.class);
    }

    private static Details place(String name) {
        return new Details(null, null, START, null, null, name, LocalDate.of(2027, 2, 10), LocalDate.of(2027, 2, 12),
                1, null, 2);
    }

    private static Details ride(double kilometres) {
        return new Details(null, null, START, null, null, null, null, null, null, kilometres, 2);
    }
}
