
package com.trippilot.trip.repository;

import java.util.List;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.trippilot.trip.entity.TripActivity;

public interface TripActivityRepository
        extends JpaRepository<TripActivity, Long> {

    List<TripActivity> findAllByTripIdOrderBySortOrderAscIdAsc(Long tripId);

    Optional<TripActivity> findByIdAndTripId(Long id, Long tripId);

    boolean existsByTripIdAndProviderAndProviderPlaceId(
            Long tripId,
            String provider,
            String providerPlaceId
    );

    int countByTripId(Long tripId);
    Optional<TripActivity> findTopByTripIdOrderBySortOrderDescIdDesc(
            Long tripId
    );
}
