package com.trippilot.travel;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface TravelOfferRepository extends JpaRepository<TravelOffer, Long> {

    /** The offers used by one version of an itinerary, in travel order. */
    @Query("""
            select o from TravelOffer o where o.id in (
                select i.travelOfferId from ItineraryItem i join ItineraryDay d on i.dayId = d.id
                where d.itineraryId = :itineraryId)
            order by o.startsAt, o.id
            """)
    List<TravelOffer> findAllInItinerary(Long itineraryId);

    List<TravelOffer> findAllByTripIdOrderByStartsAtAscIdAsc(Long tripId);
}
