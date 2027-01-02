package com.trippilot.monitoring;

import java.util.Map;

import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** For a service outside that asks every minute whether TripPilot works, and calls somebody if it does not. */
@RestController
class StatusController {

    static final String PATH = "/api/v1/status";

    private final Alarms alarms;

    StatusController(Alarms alarms) {
        this.alarms = alarms;
    }

    /** Says nothing about what is wrong, because everybody can read it. */
    @GetMapping(PATH)
    ResponseEntity<Map<String, String>> status() {
        boolean works;
        try {
            works = !alarms.isSilent();
        } catch (DataAccessException e) {
            works = false;
        }
        return ResponseEntity.status(works ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("status", works ? "OK" : "PROBLEM"));
    }
}
