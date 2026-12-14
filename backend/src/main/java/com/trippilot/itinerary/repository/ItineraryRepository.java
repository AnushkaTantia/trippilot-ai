package com.trippilot.itinerary.repository;

import com.trippilot.itinerary.entity.Itinerary;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ItineraryRepository extends JpaRepository<Itinerary, Long> {

    List<Itinerary> findAllByTripIdOrderByVersionDesc(Long tripId);

    Optional<Itinerary> findByIdAndTripId(Long id, Long tripId);

    Optional<Itinerary> findTopByTripIdOrderByVersionDesc(Long tripId);
}