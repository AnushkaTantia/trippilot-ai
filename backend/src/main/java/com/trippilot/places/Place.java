package com.trippilot.places;

import java.util.Optional;

public record Place(String id, String name, String address, double latitude, double longitude,
        String source) {

    private static final String AT = "at:";

    public Point point() {
        return new Point(latitude, longitude);
    }

    /** Whether the user meant exactly this place: "Rourkela" or "rourkela, Odisha". */
    public boolean isCalled(String text) {
        String[] parts = text.strip().split("\\s*,\\s*");
        return parts.length > 0 && name.equalsIgnoreCase(parts[0])
                && (parts.length == 1 || address.toLowerCase().contains(parts[1].toLowerCase()));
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
