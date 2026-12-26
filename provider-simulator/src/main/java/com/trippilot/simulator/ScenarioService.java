package com.trippilot.simulator;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** Failures that can be switched on from the control panel. */
@Service
class ScenarioService {

    record Scenario(String name, String description, boolean enabled) { }

    private static final long SLOW_RESPONSE_MILLIS = 8_000;

    private final JdbcClient jdbc;

    ScenarioService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    List<Scenario> all() {
        return jdbc.sql("SELECT name, description, enabled FROM sim_scenarios ORDER BY name")
                .query(Scenario.class).list();
    }

    void set(String name, boolean enabled) {
        int updated = jdbc.sql("UPDATE sim_scenarios SET enabled = ? WHERE name = ?")
                .params(enabled, name).update();
        if (updated == 0 && all().stream().noneMatch(scenario -> scenario.name().equals(name))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown scenario");
        }
    }

    boolean isEnabled(String name) {
        return jdbc.sql("SELECT enabled FROM sim_scenarios WHERE name = ?")
                .param(name).query(Boolean.class).optional().orElse(false);
    }

    /** Applies outages and slowness that affect every provider call. */
    void beforeProviderCall() {
        if (isEnabled("PROVIDER_DOWN")) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "Provider is temporarily unavailable");
        }
        if (isEnabled("SLOW_RESPONSES")) {
            try {
                Thread.sleep(SLOW_RESPONSE_MILLIS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
