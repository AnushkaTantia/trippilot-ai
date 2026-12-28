package com.trippilot.places;

import java.time.LocalDate;
import java.time.LocalTime;

/** When the sun rises and sets, in Indian time and correct to a few minutes. */
public record Daylight(LocalTime sunrise, LocalTime sunset) {

    /** Indian time is the time of the sun at this longitude. */
    private static final double MERIDIAN = 82.5;
    private static final double MINUTES_PER_DEGREE = 4;
    /** The top of the sun is seen before its middle is above the horizon. */
    private static final double HORIZON = Math.toRadians(-0.833);

    public static Daylight at(Point point, LocalDate date) {
        double year = Math.toRadians(360.0 * (date.getDayOfYear() - 81) / 365);
        double tilt = Math.toRadians(23.45) * Math.sin(year);
        // The earth is not always equally fast, so noon moves by some minutes in a year.
        double shift = 9.87 * Math.sin(2 * year) - 7.53 * Math.cos(year) - 1.5 * Math.sin(year);
        double noon = 12 * 60 + MINUTES_PER_DEGREE * (MERIDIAN - point.longitude()) - shift;
        double latitude = Math.toRadians(point.latitude());
        double half = MINUTES_PER_DEGREE * Math.toDegrees(Math.acos(
                (Math.sin(HORIZON) - Math.sin(latitude) * Math.sin(tilt)) / (Math.cos(latitude) * Math.cos(tilt))));
        return new Daylight(time(noon - half), time(noon + half));
    }

    private static LocalTime time(double minutes) {
        return LocalTime.MIN.plusMinutes(Math.round(minutes));
    }
}
