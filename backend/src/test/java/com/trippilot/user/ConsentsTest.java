package com.trippilot.user;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import com.trippilot.user.service.Consents;

class ConsentsTest {

    /** Otherwise nobody could register, or people would agree to a text that they did not see. */
    @Test
    void theWebAppShowsTheVersionThatPeopleAgreeTo() throws Exception {
        assertThat(Files.readString(Path.of("../frontend/src/lib/policies.ts")))
                .contains("POLICIES_VERSION = '" + Consents.VERSION + "'");
    }
}
