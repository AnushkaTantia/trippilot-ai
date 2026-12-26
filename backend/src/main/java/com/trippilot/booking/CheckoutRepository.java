package com.trippilot.booking;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

public interface CheckoutRepository extends JpaRepository<Checkout, Long> {

    Optional<Checkout> findByUserIdAndIdempotencyKey(Long userId, String idempotencyKey);

    Optional<Checkout> findFirstByTripIdAndStatusIn(Long tripId, Collection<CheckoutStatus> statuses);

    Optional<Checkout> findFirstByTripIdOrderByIdDesc(Long tripId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Checkout c where c.id = :id")
    Optional<Checkout> lock(Long id);

    @Query("select c.id from Checkout c where c.orderId = :orderId")
    Optional<Long> findIdByOrderId(String orderId);

    @Query("select c.id from Checkout c where c.nextRunAt <= :now order by c.nextRunAt")
    List<Long> findDue(LocalDateTime now, Limit limit);

    /** Takes a checkout for a while. Only one server gets 1 back; if it crashes, the lease runs out. */
    @Modifying
    @Query("update Checkout c set c.nextRunAt = :leaseEnd where c.id = :id and c.nextRunAt <= :now")
    int claim(Long id, LocalDateTime now, LocalDateTime leaseEnd);
}
