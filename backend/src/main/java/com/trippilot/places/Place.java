package com.trippilot.places;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * @param visit only known for sights, and not for all of them
 * @param serves food that a restaurant is known to have, otherwise null
 * @param hotel  what is known about a hotel, otherwise null
 */
public record Place(String id, String name, String address, double latitude, double longitude,
        String source, @JsonInclude(JsonInclude.Include.NON_NULL) VisitInfo visit,
        @JsonInclude(JsonInclude.Include.NON_NULL) List<Food> serves,
        @JsonInclude(JsonInclude.Include.NON_NULL) HotelInfo hotel) {

    private static final String AT = "at:";
    private static final double SAME_SIGHT_KM = 1;
    private static final double SAME_SPOT_KM = 0.025;
    private static final Set<String> COMMON_WORDS = Set.of("the", "of", "and", "sri", "shri", "shree",
            "temple", "mandir", "church", "cathedral",
            "monastery", "gompa", "shrine", "dargah");

    public Place(String id, String name, String address, double latitude, double longitude, String source) {
        this(id, name, address, latitude, longitude, source, null);
    }

    public Place(String id, String name, String address, double latitude, double longitude, String source,
            VisitInfo visit) {
        this(id, name, address, latitude, longitude, source, visit, null, null);
    }

    public Place(String id, String name, String address, double latitude, double longitude, String source,
            VisitInfo visit, List<Food> serves) {
        this(id, name, address, latitude, longitude, source, visit, serves, null);
    }

    Place with(VisitInfo newVisit) {
        return new Place(id, name, address, latitude, longitude, source, newVisit, serves, hotel);
    }

    public Point point() {
        return new Point(latitude, longitude);
    }

    /** Whether the user meant exactly this place: "Rourkela" or "rourkela, Odisha". */
    public boolean isCalled(String text) {
        String[] parts = text.strip().split("\\s*,\\s*");
        return parts.length > 0 && name.equalsIgnoreCase(parts[0])
                && (parts.length == 1 || address.toLowerCase().contains(parts[1].toLowerCase()));
    }

    /**
     * "Durgiana Temple" and "Shri Durgiana Mandir" next to each other are one sight. On the same spot the
     * names do not matter: "Jal Mahal" is also called "Lake Palace".
     */
    public boolean isSameSightAs(Place other) {
        double kilometres = point().distanceTo(other.point());
        if (kilometres <= SAME_SPOT_KM || kilometres > SAME_SIGHT_KM) {
            return kilometres <= SAME_SPOT_KM;
        }
        List<String> mine = words(name);
        List<String> others = words(other.name);
        return contains(mine, others) || contains(others, mine);
    }

    /** "Chhota Imambara Lucknow" is named "Chhota Imambara", but not the other way round. */
    boolean isNamed(String text) {
        return contains(words(name), words(text));
    }

    private static boolean contains(List<String> words, List<String> wanted) {
        return !wanted.isEmpty() && wanted.stream().allMatch(one -> words.stream().anyMatch(word ->
                word.equals(one) || isMisspelled(word, one) || word.length() > 2 && one.length() > 2
                        && (word.startsWith(one) || one.startsWith(word))));
    }

    /**
     * Free maps contain "Nahargah" and "Jaighar" next to "Nahargarh" and "Jaigarh": long words with one
     * letter too many or wrong, or with the same letters in another order.
     */
    private static boolean isMisspelled(String a, String b) {
        String longer = a.length() >= b.length() ? a : b;
        String shorter = a.length() >= b.length() ? b : a;
        if (shorter.length() < 6 || longer.length() - shorter.length() > 1) {
            return false;
        }
        int same = 0;
        while (same < shorter.length() && longer.charAt(same) == shorter.charAt(same)) {
            same++;
        }
        boolean isSameLength = longer.length() == shorter.length();
        return longer.substring(Math.min(same + 1, longer.length()))
                .equals(shorter.substring(Math.min(isSameLength ? same + 1 : same, shorter.length())))
                || isSameLength && Arrays.equals(a.chars().sorted().toArray(), b.chars().sorted().toArray());
    }

    private static List<String> words(String name) {
        String plain = Normalizer.normalize(name, Normalizer.Form.NFD).replaceAll("[\\p{M}'’`]", "");
        return Arrays.stream(plain.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+"))
                .filter(word -> !word.isBlank() && !COMMON_WORDS.contains(word)).toList();
    }

    /** An id for a town that says where it is, so nothing has to be stored. */
    static String idAt(double latitude, double longitude) {
        return AT + latitude + "," + longitude;
    }

    public static Optional<Point> pointOf(String id) {
        String[] parts = id.startsWith(AT) ? id.substring(AT.length()).split(",") : new String[0];
        try {
            return parts.length == 2
                    ? Optional.of(new Point(Double.parseDouble(parts[0]), Double.parseDouble(parts[1])))
                    : Optional.empty();
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }
}
