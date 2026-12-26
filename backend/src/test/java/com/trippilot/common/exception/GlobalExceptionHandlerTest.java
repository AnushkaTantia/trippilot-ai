package com.trippilot.common.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import com.trippilot.destination.provider.GeoapifyProviderException;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void providerFailureBecomesBadGateway() {
        var problem = handler.handleProviderFailure(
                new GeoapifyProviderException("Provider is down"));

        assertThat(problem.getStatus()).isEqualTo(502);
        assertThat(problem.getDetail()).isEqualTo("Provider is down");
    }

    @Test
    void unexpectedErrorHidesInternalDetails() throws Exception {
        var problem = handler.handleUnexpected(
                new IllegalStateException("secret table name"));

        assertThat(problem.getStatus()).isEqualTo(500);
        assertThat(problem.getDetail()).doesNotContain("secret");
    }

    @Test
    void securityErrorsAreLeftToSpringSecurity() {
        assertThatThrownBy(() ->
                handler.handleUnexpected(new AccessDeniedException("no")))
                .isInstanceOf(AccessDeniedException.class);
    }
}
