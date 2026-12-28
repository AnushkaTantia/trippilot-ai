package com.trippilot.places;

import java.util.List;

/** Adds entry fees and opening hours to the sights that another provider finds. */
class SightInfoProvider implements PlaceProvider {

    private final PlaceProvider provider;
    private final VisitGuide guide;

    SightInfoProvider(PlaceProvider provider, VisitGuide guide) {
        this.provider = provider;
        this.guide = guide;
    }

    @Override
    public List<Place> findLocations(String text) {
        return provider.findLocations(text);
    }

    @Override
    public List<Place> suggest(String text) {
        return provider.suggest(text);
    }

    @Override
    public List<Place> findNearby(Point center, PlaceKind kind, int limit) {
        List<Place> places = provider.findNearby(center, kind, limit);
        if (kind == PlaceKind.HOTEL || kind == PlaceKind.RESTAURANT) {
            return places;
        }
        boolean isUsuallyFree = kind == PlaceKind.BEACHES || kind == PlaceKind.TEMPLES;
        return places.stream()
                .filter(place -> place.source().equals(BuiltInPlaceProvider.SOURCE) || !guide.isPartOfAnother(place))
                .map(guide::describe)
                .map(place -> place.visit() == null && isUsuallyFree ? place.with(VisitInfo.USUALLY_FREE) : place)
                .toList();
    }
}
