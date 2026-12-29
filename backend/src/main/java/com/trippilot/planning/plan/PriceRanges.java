package com.trippilot.planning.plan;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.trippilot.planning.plan.TripPlan.Category;
import com.trippilot.planning.plan.TripPlan.Item;
import com.trippilot.travel.PriceRange;

/** Between which amounts a whole trip usually is. */
final class PriceRanges {

    /** Some meals cost half and some twice as much, but not all of them on one trip. */
    private static final double CHEAP_FOOD = 0.6;
    private static final double GOOD_FOOD = 1.6;

    private PriceRanges() { }

    /**
     * Prices of the same kind go up together, so they are added. But a trip hardly ever has the dearest flight, the
     * dearest hotel and the dearest food at once, so the kinds count like independent errors: the root of the sum of
     * squares.
     */
    static PriceRange of(List<Item> items, BigDecimal total) {
        Map<Category, Double> less = new EnumMap<>(Category.class);
        Map<Category, Double> more = new EnumMap<>(Category.class);
        for (Item item : items) {
            double cost = item.cost().doubleValue();
            PriceRange range = item.offer() == null ? null : item.offer().range();
            if (item.category() == Category.FOOD) {
                less.merge(Category.FOOD, cost * (1 - CHEAP_FOOD), Double::sum);
                more.merge(Category.FOOD, cost * (GOOD_FOOD - 1), Double::sum);
            } else if (range != null && cost > 0) {
                less.merge(item.category(), cost - range.low().doubleValue(), Double::sum);
                more.merge(item.category(), range.high().doubleValue() - cost, Double::sum);
            }
        }
        return PriceRange.of(total.doubleValue() - together(less), total.doubleValue() + together(more));
    }

    private static double together(Map<Category, Double> parts) {
        return Math.sqrt(parts.values().stream().mapToDouble(part -> part * part).sum());
    }
}
