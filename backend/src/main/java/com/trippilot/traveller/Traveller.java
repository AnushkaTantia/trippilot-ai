package com.trippilot.traveller;

import java.time.LocalDate;

/** Somebody as they stand on their ID card, and what they wish for. Wishes are null if they do not matter. */
public record Traveller(Long id, String name, LocalDate birthDate, Gender gender, Berth berth, Seat seat, Meal meal) {

    public enum Gender { FEMALE, MALE, OTHER }

    public enum Berth { LOWER, MIDDLE, UPPER, SIDE_LOWER, SIDE_UPPER }

    public enum Seat { WINDOW, AISLE }

    public enum Meal { VEGETARIAN, NON_VEGETARIAN, JAIN }
}
