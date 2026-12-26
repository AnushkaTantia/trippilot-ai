package com.trippilot.planning.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.trippilot.planning.entity.PlanningMessage;

public interface PlanningMessageRepository extends JpaRepository<PlanningMessage, Long> {

    List<PlanningMessage> findAllBySessionIdOrderBySequenceNumberAsc(Long sessionId);

    int countBySessionId(Long sessionId);
}
