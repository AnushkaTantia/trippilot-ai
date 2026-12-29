package com.trippilot.places;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.fasterxml.jackson.annotation.JsonInclude;

import tools.jackson.databind.JsonNode;

/**
 * What the map knows about a hotel. For most of them that is little, so every part can be missing. Anybody can write
 * into the map, so nothing is taken over that does not look right.
 *
 * @param checkIn  for example "14:00"
 * @param checkOut for example "11:00"
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record HotelInfo(String address, Double stars, Integer rooms, String checkIn, String checkOut, String phone,
        String website, List<Facility> facilities) {

    public enum Facility { WIFI, AIR_CONDITIONING, BREAKFAST, RESTAURANT, PARKING, POOL, LIFT, CARDS, UPI }

    private static final Pattern PHONE = Pattern.compile("\\+?[0-9][0-9 ()/-]{5,19}");
    private static final Pattern TIME = Pattern.compile("([01]?\\d|2[0-3]):[0-5]\\d");
    private static final Pattern STARS = Pattern.compile("([1-5](?:\\.5)?)S?");
    private static final Pattern ROOMS = Pattern.compile("[1-9]\\d{0,3}");
    private static final Set<String> NO = Set.of("", "no", "none", "unknown");

    public HotelInfo {
        facilities = facilities == null ? List.of() : List.copyOf(facilities);
    }

    /** Null if the map knows nothing but the name. */
    static HotelInfo of(JsonNode tags) {
        List<Facility> facilities = new ArrayList<>();
        add(facilities, Facility.WIFI, Set.of("wlan", "yes", "wifi").contains(text(tags, "internet_access")));
        add(facilities, Facility.AIR_CONDITIONING, has(tags, "air_conditioning"));
        add(facilities, Facility.BREAKFAST, has(tags, "breakfast"));
        add(facilities, Facility.RESTAURANT, has(tags, "restaurant"));
        add(facilities, Facility.PARKING, has(tags, "parking"));
        add(facilities, Facility.POOL, has(tags, "swimming_pool"));
        add(facilities, Facility.LIFT, has(tags, "elevator"));
        add(facilities, Facility.CARDS, has(tags, "payment:cards") || has(tags, "payment:credit_cards")
                || has(tags, "payment:debit_cards"));
        add(facilities, Facility.UPI, has(tags, "payment:upi"));
        String stars = first(STARS, text(tags, "stars"));
        String rooms = first(ROOMS, text(tags, "rooms"));
        HotelInfo info = new HotelInfo(address(tags), stars == null ? null : Double.valueOf(stars.replace("S", "")),
                rooms == null ? null : Integer.valueOf(rooms), time(tags, "check_in"), time(tags, "check_out"),
                phone(tags), website(tags), facilities);
        return info.equals(new HotelInfo(null, null, null, null, null, null, null, null)) ? null : info;
    }

    /** Whether people can ask the hotel something themselves. */
    boolean canBeAsked() {
        return phone != null || website != null;
    }

    private static void add(List<Facility> facilities, Facility facility, boolean isThere) {
        if (isThere) {
            facilities.add(facility);
        }
    }

    private static boolean has(JsonNode tags, String key) {
        return !NO.contains(text(tags, key).toLowerCase(Locale.ROOT));
    }

    private static String text(JsonNode tags, String key) {
        return tags.path(key).asString("").strip();
    }

    /** Several values are separated by a semicolon. The first one is enough. */
    private static String first(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text.split(";")[0].strip());
        return matcher.matches() ? matcher.group() : null;
    }

    private static String time(JsonNode tags, String key) {
        Matcher matcher = TIME.matcher(text(tags, key));
        return matcher.find() ? matcher.group() : null;
    }

    private static String phone(JsonNode tags) {
        return Stream.of("phone", "contact:phone", "contact:mobile", "mobile")
                .map(key -> first(PHONE, text(tags, key).replaceAll("[;,].*", ""))).filter(number -> number != null)
                .findFirst().orElse(null);
    }

    private static String website(JsonNode tags) {
        for (String key : List.of("website", "contact:website", "url")) {
            String address = text(tags, key).split("[;\\s]")[0];
            if (address.isEmpty()) {
                continue;
            }
            String full = address.contains(":") ? address : "https://" + address;
            try {
                URI uri = URI.create(full);
                if (Set.of("http", "https").contains(uri.getScheme().toLowerCase(Locale.ROOT)) && uri.getHost() != null
                        && uri.getHost().contains(".") && full.length() <= 300) {
                    return full;
                }
            } catch (IllegalArgumentException e) {
                // Not an address. Perhaps the next one is.
            }
        }
        return null;
    }

    private static String address(JsonNode tags) {
        String full = text(tags, "addr:full");
        String street = Stream.of("addr:housenumber", "addr:street").map(key -> text(tags, key))
                .filter(part -> !part.isEmpty()).collect(Collectors.joining(" "));
        String town = Stream.of("addr:city", "addr:postcode").map(key -> text(tags, key))
                .filter(part -> !part.isEmpty()).collect(Collectors.joining(" "));
        String address = !full.isEmpty() ? full : street.isEmpty() ? "" : Stream.of(street,
                text(tags, "addr:suburb"), town).filter(part -> !part.isEmpty()).collect(Collectors.joining(", "));
        return address.isEmpty() || address.length() > 200 ? null : address;
    }
}
