package com.trippilot.itinerary.repository;

import com.trippilot.itinerary.entity.ItineraryItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ItineraryItemRepository extends JpaRepository<ItineraryItem, Long> {

    List<ItineraryItem> findAllByDayIdOrderBySortOrderAsc(Long dayId);

    Optional<ItineraryItem> findByIdAndDayId(Long id, Long dayId);

    void deleteAllByDayId(Long dayId);
}