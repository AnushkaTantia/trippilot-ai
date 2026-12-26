package com.trippilot.trip.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.trippilot.trip.entity.TripMember;

public interface TripMemberRepository extends JpaRepository<TripMember, Long> {

    List<TripMember> findAllByTripIdOrderByIdAsc(Long tripId);

    Optional<TripMember> findByTripIdAndUserId(Long tripId, Long userId);
}
