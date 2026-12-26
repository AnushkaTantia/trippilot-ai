package com.trippilot.group;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.trippilot.group.Split.Transfer;

class SplitTest {

    @Test
    void sharesAddUpToTheExactAmount() {
        Map<Long, BigDecimal> shares = Split.equally(new BigDecimal("100.00"), List.of(1L, 2L, 3L));

        assertThat(shares.values()).containsExactly(
                new BigDecimal("33.34"), new BigDecimal("33.33"), new BigDecimal("33.33"));
    }

    @Test
    void debtsAreSettledWithFewPayments() {
        List<Transfer> transfers = Split.settle(Map.of(
                1L, new BigDecimal("300"), 2L, new BigDecimal("-100"), 3L, new BigDecimal("-200")));

        assertThat(transfers).containsExactlyInAnyOrder(
                new Transfer(3L, 1L, new BigDecimal("200")), new Transfer(2L, 1L, new BigDecimal("100")));
    }

    @Test
    void nobodyPaysWhenEverythingIsEven() {
        assertThat(Split.settle(Map.of(1L, new BigDecimal("0.00"), 2L, BigDecimal.ZERO))).isEmpty();
        assertThat(Split.settle(Map.of())).isEmpty();
    }
}
