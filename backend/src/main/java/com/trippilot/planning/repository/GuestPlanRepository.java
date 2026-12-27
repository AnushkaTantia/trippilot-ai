package com.trippilot.planning.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.trippilot.planning.entity.GuestPlan;

import jakarta.persistence.LockModeType;

public interface GuestPlanRepository extends JpaRepository<GuestPlan, String> {

    Optional<GuestPlan> findByIdAndSessionIdIsNullAndExpiresAtAfter(String id, LocalDateTime now);

    /** Locks the row, so two clicks cannot take the same plan twice. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from GuestPlan p where p.id = :id and p.expiresAt > :now")
    Optional<GuestPlan> findForUpdate(String id, LocalDateTime now);

    @Modifying
    @Query("delete from GuestPlan p where p.expiresAt <= :now")
    int deleteExpired(LocalDateTime now);
}
