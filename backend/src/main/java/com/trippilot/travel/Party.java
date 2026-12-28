package com.trippilot.travel;

import java.util.List;

/** Who travels. The ages of the children decide about fares, beds and tickets. */
public record Party(int travelers, List<Integer> childAges) {

    /** Bigger children need a bed like an adult. */
    private static final int BIG_CHILD = 12;
    /** Smaller children sleep in their parents' bed. */
    private static final int OWN_BED = 5;

    public int adults() {
        return travelers - childAges.size();
    }

    public int youngerThan(int age) {
        return (int) childAges.stream().filter(child -> child < age).count();
    }

    /** At most two adults and four people in a room. Babies and small children do not count. */
    public int rooms() {
        int withBed = travelers - youngerThan(OWN_BED);
        return Math.max((travelers - youngerThan(BIG_CHILD) + 1) / 2, (withBed + 3) / 4);
    }

    public boolean needsExtraBed() {
        return travelers - youngerThan(OWN_BED) > 2 * rooms();
    }
}
