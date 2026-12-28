package com.trippilot.places;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Free OpenStreetMap services and Wikidata, used when there is no Geoapify key. They are meant for light use. */
@ConfigurationProperties("trippilot.open-maps")
record OpenMapProperties(@DefaultValue("true") boolean enabled,
        @DefaultValue("https://photon.komoot.io") String photonUrl,
        @DefaultValue("https://nominatim.openstreetmap.org") String nominatimUrl,
        @DefaultValue("https://overpass-api.de") String overpassUrl,
        @DefaultValue("https://query.wikidata.org") String wikidataUrl,
        @DefaultValue("trip-planner/1.0") String userAgent) { }
