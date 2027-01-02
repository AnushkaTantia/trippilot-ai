package com.trippilot.monitoring;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ErrorLogTest {

    @Test
    void addressesSecretsAndLongNumbersAreNotKept() {
        assertThat(ErrorLog.withoutSecrets("Duplicate entry 'asha.k+1@mail.example.com' for key 'uq_users_email'"))
                .isEqualTo("Duplicate entry '(address)' for key 'uq_users_email'");
        assertThat(ErrorLog.withoutSecrets("GET /join/3QeJ9xXv-7Hk2_pLmN0aBcDeFgH1iJkL failed for 9876543210"))
                .isEqualTo("GET /join/(secret) failed for (number)");
    }

    @Test
    void whatHelpsToFindTheMistakeStays() {
        String useful = "SQLIntegrityConstraintViolationException at ExpenseService.shareEarlier, line 214 (trip 1234)";
        assertThat(ErrorLog.withoutSecrets(useful)).isEqualTo(useful);
    }
}
