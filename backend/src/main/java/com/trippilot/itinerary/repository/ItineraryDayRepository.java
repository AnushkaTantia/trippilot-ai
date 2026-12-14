package com.trippilot.itinerary.repository;

import com.trippilot.itinerary.entity.ItineraryDay;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ItineraryDayRepository extends JpaRepository<ItineraryDay, Long> {

    List<ItineraryDay> findAllByItineraryIdOrderByDayNumberAsc(Long itineraryId);

    Optional<ItineraryDay> findByIdAndItineraryId(Long id, Long itineraryId);
}