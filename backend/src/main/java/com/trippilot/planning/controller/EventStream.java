package com.trippilot.planning.controller;

import java.io.IOException;

import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** An answer that arrives in pieces, so that people can see what is happening while they wait. */
class EventStream extends SseEmitter {

    private static final long TIMEOUT_MILLIS = 180_000;

    EventStream() {
        super(TIMEOUT_MILLIS);
    }

    /** If the browser has gone, the work is still finished and saved. */
    void tell(String event, Object data) {
        try {
            send(event().name(event).data(data, MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException ignored) {
            // Nobody is listening any more.
        }
    }
}
