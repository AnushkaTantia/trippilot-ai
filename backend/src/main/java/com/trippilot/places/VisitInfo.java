package com.trippilot.places;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * What a visit costs and when it is possible. Whatever is not known is null.
 *
 * @param fee     rupees for one adult from India
 * @param ticket  sights with the same ticket are paid once a day
 * @param freeUnder children below this age need no ticket
 * @param notices rules that replace the normal ones for some weeks
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record VisitInfo(Integer fee, Source source, String hours, Integer minutes, String ticket, String tip,
        List<Notice> notices, Walk walk, Integer freeUnder) {

    /** Small children go in free almost everywhere. */
    private static final int USUALLY_FREE_UNDER = 5;

    /** CHECKED: looked up for TripPilot. MAP: from the free map. USUAL: places like this one are free. */
    public enum Source { CHECKED, MAP, USUAL }

    public record Notice(LocalDate from, LocalDate to, Integer fee, String ticket, String tip) {
        private boolean contains(LocalDate date) {
            return !date.isBefore(from) && !date.isAfter(to);
        }
    }

    public static final VisitInfo USUALLY_FREE = new VisitInfo(0, Source.USUAL, null, null, null, null, List.of());

    public VisitInfo(Integer fee, Source source, String hours, Integer minutes, String ticket, String tip,
            List<Notice> notices) {
        this(fee, source, hours, minutes, ticket, tip, notices, null, null);
    }

    public VisitInfo {
        notices = notices == null ? List.of() : List.copyOf(notices);
    }

    /** The rules on this day. */
    public VisitInfo on(LocalDate date) {
        return notices.stream().filter(notice -> notice.contains(date)).findFirst()
                .map(notice -> new VisitInfo(notice.fee(), source, hours, minutes, notice.ticket(), notice.tip(),
                        List.of(), walk, freeUnder))
                .orElse(this);
    }

    public int ageOfFirstTicket() {
        return freeUnder == null ? USUALLY_FREE_UNDER : freeUnder;
    }

    /** Adds what only somebody else knows. */
    VisitInfo completedBy(VisitInfo other) {
        return new VisitInfo(fee == null ? other.fee : fee, fee == null && other.fee != null ? other.source : source,
                hours == null ? other.hours : hours, minutes == null ? other.minutes : minutes, ticket, tip, notices,
                walk == null ? other.walk : walk, freeUnder);
    }

    VisitInfo with(Walk newWalk) {
        return new VisitInfo(fee, source, hours, minutes, ticket, tip, notices, newWalk, freeUnder);
    }

    @JsonIgnore
    public Optional<OpeningHours> openingHours() {
        return OpeningHours.parse(hours);
    }

    /**
     * "Entry ₹50 a person. Open 10:00 to 17:00, closed on Mondays."
     *
     * @param isPaid the ticket was already bought at another sight on this day
     */
    public String describe(LocalDate date, boolean isPaid) {
        List<String> parts = new ArrayList<>();
        if (isPaid) {
            parts.add("Included in the %s you already have".formatted(ticket));
        } else if (fee == null) {
            parts.add("Entry fee is an estimate");
        } else if (fee == 0) {
            parts.add(source == Source.USUAL ? "Usually free" : "Free entry");
        } else {
            parts.add("Entry %s₹%d a person".formatted(source == Source.CHECKED ? "" : "about ", fee));
        }
        openingHours().ifPresent(opening -> {
            String words = opening.describe(date);
            // Volunteers write the hours on the map, and nobody checks them.
            parts.add(source == Source.CHECKED ? words : words + " according to the map");
        });
        if (tip != null && !isPaid) {
            parts.add(tip.replaceAll("\\.$", ""));
        }
        return String.join(". ", parts) + ".";
    }
}
