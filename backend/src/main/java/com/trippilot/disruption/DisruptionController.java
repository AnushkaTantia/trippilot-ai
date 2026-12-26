package com.trippilot.disruption;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.trippilot.common.Hmac;
import com.trippilot.disruption.DisruptionService.Disruption;

import tools.jackson.databind.json.JsonMapper;

@RestController
@RequestMapping("/api/v1")
class DisruptionController {

    record ProviderEvent(String eventId, String type, String bookingReference, int delayMinutes) { }

    private final DisruptionService disruptions;
    private final JsonMapper json;
    private final String webhookSecret;

    DisruptionController(DisruptionService disruptions, JsonMapper json,
            @Value("${simulator.webhook-secret}") String webhookSecret) {
        this.disruptions = disruptions;
        this.json = json;
        this.webhookSecret = webhookSecret;
    }

    @PostMapping("/webhooks/providers")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void providerEvent(@RequestBody byte[] body,
            @RequestHeader(name = "X-Provider-Signature", required = false) String signature) {
        if (!Hmac.matches(body, webhookSecret, signature)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid signature");
        }
        ProviderEvent event = json.readValue(body, ProviderEvent.class);
        if ("DELAYED".equals(event.type())) {
            disruptions.delayed(event.eventId(), event.bookingReference(), event.delayMinutes());
        }
    }

    @GetMapping("/trips/{tripId}/disruptions")
    List<Disruption> list(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId) {
        return disruptions.list(jwt.getSubject(), tripId);
    }

    @PostMapping("/trips/{tripId}/disruptions/{id}/approve")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void approve(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId, @PathVariable Long id) {
        disruptions.approve(jwt.getSubject(), tripId, id);
    }

    @PostMapping("/trips/{tripId}/disruptions/{id}/dismiss")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void dismiss(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId, @PathVariable Long id) {
        disruptions.dismiss(jwt.getSubject(), tripId, id);
    }
}
