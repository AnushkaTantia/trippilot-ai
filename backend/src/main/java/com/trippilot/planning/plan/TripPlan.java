package com.trippilot.planning.plan;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import com.trippilot.places.Place;
import com.trippilot.places.WeatherService.DailyWeather;
import com.trippilot.planning.plan.PlanRequest.Comfort;
import com.trippilot.travel.Offer;

/** A complete door-to-door plan. Every cost says where it comes from. */
public record TripPlan(
        String title,
        PlanRequest request,
        Place origin,
        Place destination,
        Comfort comfort,
        List<Day> days,
        Map<Category, BigDecimal> costs,
        BigDecimal total,
        String currency,
        List<Alternative> alternatives,
        List<String> warnings) {

    public enum Category { TRANSPORT, STAY, LOCAL_TRAVEL, FOOD, ACTIVITIES }

    public enum ItemType { TRAVEL, CAB, STAY, VISIT, MEAL }

    /** PROVIDER: a bookable price. ESTIMATE: our own guess. NONE: no cost shown on this line. */
    public enum CostSource { PROVIDER, ESTIMATE, NONE }

    public record Day(int number, LocalDate date, String title, DailyWeather weather, List<Item> items) { }

    public record Item(ItemType type, Category category, String title, String note,
            LocalDateTime start, LocalDateTime end, Place place, BigDecimal cost,
            CostSource costSource, Offer offer) { }

    public record Alternative(Comfort comfort, BigDecimal total) { }
}
