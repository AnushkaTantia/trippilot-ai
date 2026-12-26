package com.trippilot.trip.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.trippilot.trip.entity.Trip;

import jakarta.persistence.LockModeType;

/** Every lookup goes through trip membership, so access rules cannot be forgotten. */
public interface TripRepository extends JpaRepository<Trip, Long> {

    @Query("""
            select t from Trip t join TripMember m on m.tripId = t.id
            where m.userId = :userId order by t.startDate desc, t.id desc
            """)
    List<Trip> findAllForMember(Long userId);

    @Query("""
            select t from Trip t join TripMember m on m.tripId = t.id
            where t.id = :id and m.userId = :userId
            """)
    Optional<Trip> findViewable(Long id, Long userId);

    @Query("""
            select t from Trip t join TripMember m on m.tripId = t.id
            where t.id = :id and m.userId = :userId
              and m.role in (com.trippilot.trip.entity.TripRole.OWNER,
                             com.trippilot.trip.entity.TripRole.EDITOR)
            """)
    Optional<Trip> findEditable(Long id, Long userId);

    @Query("""
            select t from Trip t join TripMember m on m.tripId = t.id
            where t.id = :id and m.userId = :userId
              and m.role = com.trippilot.trip.entity.TripRole.OWNER
            """)
    Optional<Trip> findOwned(Long id, Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Trip t where t.id = :id")
    Optional<Trip> lock(Long id);
}
