package com.trippilot.planning.plan;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import com.trippilot.places.Place;
import com.trippilot.places.WeatherService.Climate;
import com.trippilot.places.WeatherService.DailyWeather;
import com.trippilot.planning.plan.PlanRequest.Comfort;
import com.trippilot.travel.Offer;

/** A complete door-to-door plan. Every cost says where it comes from. The climate is null when a forecast is known. */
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
        List<String> warnings,
        Climate climate) {

    public enum Category { TRANSPORT, STAY, LOCAL_TRAVEL, FOOD, ACTIVITIES }

    /** EVENT is something that people added themselves. */
    public enum ItemType { TRAVEL, CAB, STAY, VISIT, MEAL, EVENT }

    /** PROVIDER: a bookable price. CHECKED: looked up by us. ESTIMATE: our own guess. NONE: nothing to pay. */
    public enum CostSource { PROVIDER, CHECKED, ESTIMATE, NONE }

    public record Day(int number, LocalDate date, String title, DailyWeather weather, List<Item> items) { }

    public record Item(ItemType type, Category category, String title, String note,
            LocalDateTime start, LocalDateTime end, Place place, BigDecimal cost,
            CostSource costSource, Offer offer) { }

    public record Alternative(Comfort comfort, BigDecimal total) { }
}
