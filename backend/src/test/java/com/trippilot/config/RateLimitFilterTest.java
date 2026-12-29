package com.trippilot.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import com.trippilot.common.store.SharedStore;

import tools.jackson.databind.json.JsonMapper;

class RateLimitFilterTest {

    private final Map<String, Long> counts = new HashMap<>();
    private final SharedStore store = new SharedStore() {
        @Override
        public Optional<String> get(String key) {
            return Optional.empty();
        }

        @Override
        public void put(String key, String value, Duration timeToLive) {
        }

        @Override
        public long increment(String key, Duration window) {
            return counts.merge(key, 1L, Long::sum);
        }
    };
    private final RateLimitFilter filter = new RateLimitFilter(store, new RateLimits(2, 1, 1, 2, 1),
            Clock.fixed(Instant.parse("2027-01-10T06:00:15Z"), ZoneOffset.UTC), JsonMapper.builder().build());

    private MockHttpServletResponse send(String method, String path, String address, String user) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setRemoteAddr(address);
        if (user != null) {
            request.setUserPrincipal(() -> user);
        }
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }

    @Test
    void loginIsLimitedPerAddress() throws Exception {
        assertThat(send("POST", "/api/v1/auth/login", "10.0.0.1", null).getStatus()).isEqualTo(200);
        assertThat(send("POST", "/api/v1/auth/login", "10.0.0.1", null).getStatus()).isEqualTo(200);

        MockHttpServletResponse refused = send("POST", "/api/v1/auth/login", "10.0.0.1", null);
        assertThat(refused.getStatus()).isEqualTo(429);
        assertThat(refused.getHeader("Retry-After")).isEqualTo("45");
        assertThat(refused.getContentAsString()).contains("Too many requests");

        assertThat(send("POST", "/api/v1/auth/login", "10.0.0.2", null).getStatus()).isEqualTo(200);
        assertThat(send("POST", "/api/v1/auth/refresh", "10.0.0.1", null).getStatus())
                .as("staying signed in is not limited").isEqualTo(200);
    }

    @Test
    void planningIsLimitedPerUserEvenFromOneAddress() throws Exception {
        assertThat(send("POST", "/api/v1/planning/plans", "10.0.0.1", "a@example.com").getStatus()).isEqualTo(200);
        assertThat(send("POST", "/api/v1/planning/plans", "10.0.0.1", "b@example.com").getStatus()).isEqualTo(200);
        assertThat(send("POST", "/api/v1/planning/plans", "10.0.0.3", "a@example.com").getStatus()).isEqualTo(429);
    }

    @Test
    void plansOfVisitorsAreLimitedPerAddressAndHour() throws Exception {
        String path = "/api/v1/planning/guest-plans";
        assertThat(send("POST", path, "10.0.0.1", null).getStatus()).isEqualTo(200);
        assertThat(send("POST", path, "10.0.0.1", null).getStatus()).isEqualTo(200);

        MockHttpServletResponse refused = send("POST", path, "10.0.0.1", null);
        assertThat(refused.getStatus()).isEqualTo(429);
        assertThat(refused.getHeader("Retry-After")).isEqualTo("3585");
        assertThat(refused.getContentAsString()).contains("Create a free account");

        // Choosing another train makes no new plan.
        assertThat(send("PUT", path + "/some-key/choices", "10.0.0.1", null).getStatus()).isEqualTo(200);
        assertThat(send("PUT", path + "/some-key/choices", "10.0.0.1", null).getStatus()).isEqualTo(429);

        assertThat(send("POST", path, "10.0.0.2", null).getStatus()).isEqualTo(200);
        assertThat(send("POST", path + "/some-key/claim", "10.0.0.1", "a@example.com").getStatus()).isEqualTo(200);
    }

    @Test
    void nobodyCanFillOurMailbox() throws Exception {
        String path = "/api/v1/support/messages";
        assertThat(send("POST", path, "10.0.0.1", null).getStatus()).isEqualTo(200);
        assertThat(send("POST", path, "10.0.0.1", null).getStatus()).isEqualTo(429);
        assertThat(send("GET", "/api/v1/support", "10.0.0.1", null).getStatus()).isEqualTo(200);
    }

    @Test
    void ordinaryRequestsAreNotLimited() throws Exception {
        for (int i = 0; i < 5; i++) {
            assertThat(send("GET", "/api/v1/trips", "10.0.0.1", "a@example.com").getStatus()).isEqualTo(200);
        }
        assertThat(counts).isEmpty();
    }
}
