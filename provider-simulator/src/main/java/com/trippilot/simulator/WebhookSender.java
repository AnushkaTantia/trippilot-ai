package com.trippilot.simulator;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Map;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.databind.json.JsonMapper;

/** Tells core-service that something happened, signed so it can check who sent it. */
@Component
class WebhookSender {

    private final RestClient client;
    private final JsonMapper json;
    private final String url;
    private final String secret;

    WebhookSender(JsonMapper json,
            @Value("${simulator.webhook.url}") String url,
            @Value("${simulator.webhook.secret}") String secret) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(10));
        this.client = RestClient.builder().requestFactory(factory).build();
        this.json = json;
        this.url = url;
        this.secret = secret;
    }

    void send(Map<String, Object> event) {
        String body = json.writeValueAsString(event);
        try {
            client.post().uri(url)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Provider-Signature", sign(body, secret))
                    .body(body.getBytes(StandardCharsets.UTF_8))
                    .retrieve().toBodilessEntity();
        } catch (RestClientException e) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY, "core-service did not accept the webhook", e);
        }
    }

    static String sign(String body, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 is not available", e);
        }
    }
}
