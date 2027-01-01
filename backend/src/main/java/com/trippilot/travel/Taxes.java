package com.trippilot.travel;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

/**
 * How much of a price is GST. Our prices are what people pay in the end, so the tax is inside them. The rates are those
 * since 22 September 2025, and docs/prices.md says where they come from.
 */
public final class Taxes {

    private static final int USUAL = 5;
    private static final int LUXURY_ROOM = 18;
    /** For one night, without the tax */
    private static final BigDecimal LUXURY_ROOM_FROM = BigDecimal.valueOf(7500);

    private Taxes() { }

    /** @param type null for things without GST, such as the entry to a monument */
    public static BigDecimal inside(OfferType type, Map<?, ?> details, BigDecimal price) {
        if (type == null || price == null || price.signum() <= 0) {
            return BigDecimal.ZERO;
        }
        String travelClass = String.valueOf(details.get("travelClass"));
        return inside(price, switch (type) {
            case FLIGHT -> travelClass.contains("Business") ? LUXURY_ROOM : USUAL;
            // Without AC, trains and buses are free of GST.
            case TRAIN -> travelClass.contains("SL") || travelClass.contains("2S") ? 0 : USUAL;
            case BUS -> travelClass.startsWith("AC") ? USUAL : 0;
            case HOTEL -> isLuxury(details, price) ? LUXURY_ROOM : USUAL;
            case CAB, RESTAURANT -> USUAL;
        });
    }

    private static boolean isLuxury(Map<?, ?> details, BigDecimal price) {
        BigDecimal perNight = price.divide(BigDecimal.valueOf(count(details, "nights") * count(details, "rooms")),
                2, RoundingMode.HALF_UP);
        return perNight.subtract(inside(perNight, USUAL)).compareTo(LUXURY_ROOM_FROM) > 0;
    }

    private static long count(Map<?, ?> details, String key) {
        return details.get(key) instanceof Number number ? Math.max(1, number.longValue()) : 1;
    }

    private static BigDecimal inside(BigDecimal price, int percent) {
        return price.multiply(BigDecimal.valueOf(percent))
                .divide(BigDecimal.valueOf(100L + percent), 2, RoundingMode.HALF_UP);
    }
}
