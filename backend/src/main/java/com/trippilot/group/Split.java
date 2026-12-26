package com.trippilot.group;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The arithmetic of sharing costs. */
final class Split {

    record Transfer(Long from, Long to, BigDecimal amount) { }

    private static final BigDecimal PAISA = new BigDecimal("0.01");

    private Split() {
    }

    /** Equal shares that add up to exactly the amount: the first people pay the odd paise. */
    static Map<Long, BigDecimal> equally(BigDecimal amount, List<Long> people) {
        BigDecimal share = amount.divide(BigDecimal.valueOf(people.size()), 2, RoundingMode.DOWN);
        BigDecimal rest = amount.subtract(share.multiply(BigDecimal.valueOf(people.size())));
        Map<Long, BigDecimal> shares = new LinkedHashMap<>();
        for (Long person : people) {
            boolean paysMore = rest.signum() > 0;
            shares.put(person, paysMore ? share.add(PAISA) : share);
            rest = paysMore ? rest.subtract(PAISA) : rest;
        }
        return shares;
    }

    /**
     * Who should pay whom. A positive balance means the person is owed money. Matching the largest
     * debt with the largest credit needs at most one payment fewer than there are people.
     */
    static List<Transfer> settle(Map<Long, BigDecimal> balances) {
        Map<Long, BigDecimal> open = new LinkedHashMap<>(balances);
        List<Transfer> transfers = new ArrayList<>();
        while (true) {
            Map.Entry<Long, BigDecimal> debtor = open.entrySet().stream()
                    .min(Map.Entry.comparingByValue()).orElse(null);
            Map.Entry<Long, BigDecimal> creditor = open.entrySet().stream()
                    .max(Map.Entry.comparingByValue(Comparator.naturalOrder())).orElse(null);
            if (debtor == null || debtor.getValue().signum() >= 0 || creditor.getValue().signum() <= 0) {
                return transfers;
            }
            BigDecimal amount = debtor.getValue().negate().min(creditor.getValue());
            transfers.add(new Transfer(debtor.getKey(), creditor.getKey(), amount));
            open.merge(debtor.getKey(), amount, BigDecimal::add);
            open.merge(creditor.getKey(), amount.negate(), BigDecimal::add);
        }
    }
}
