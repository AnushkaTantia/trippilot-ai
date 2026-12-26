package com.trippilot.planning.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.trippilot.planning.entity.PlanningSession;

import jakarta.persistence.LockModeType;

public interface PlanningSessionRepository extends JpaRepository<PlanningSession, Long> {

    Optional<PlanningSession> findByIdAndUserId(Long id, Long userId);

    /** Locks the row, so approving twice at the same moment cannot create two trips. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from PlanningSession s where s.id = :id and s.userId = :userId")
    Optional<PlanningSession> findForUpdate(Long id, Long userId);

    Optional<PlanningSession> findFirstByTripIdOrderByIdDesc(Long tripId);

    List<PlanningSession> findTop20ByUserIdOrderByIdDesc(Long userId);
}
