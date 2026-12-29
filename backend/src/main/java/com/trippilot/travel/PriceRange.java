package com.trippilot.travel;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

/** Between which prices something usually is. Rounded, because nobody knows it to the rupee. */
public record PriceRange(BigDecimal low, BigDecimal high) {

    /** From the details of an offer. Null if its price is exact. */
    public static PriceRange of(Map<?, ?> details) {
        return details.get("priceLow") instanceof Number low && details.get("priceHigh") instanceof Number high
                && high.doubleValue() > 0 ? of(low.doubleValue(), high.doubleValue()) : null;
    }

    public static PriceRange of(double low, double high) {
        return new PriceRange(rounded(low), rounded(high));
    }

    private static BigDecimal rounded(double price) {
        int step = price < 1000 ? 10 : price < 10_000 ? 100 : 500;
        return BigDecimal.valueOf(Math.round(price / step) * step).setScale(2, RoundingMode.UNNECESSARY);
    }

    @Override
    public String toString() {
        return "₹%s to ₹%s".formatted(grouped(low), grouped(high));
    }

    /** 1,26,500: Java only knows groups of three digits. */
    private static String grouped(BigDecimal price) {
        return price.toBigInteger().toString().replaceAll("(?<=\\d)(?=(\\d\\d)*\\d{3}$)", ",");
    }
}
