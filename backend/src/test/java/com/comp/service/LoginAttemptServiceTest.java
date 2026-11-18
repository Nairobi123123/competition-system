package com.comp.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoginAttemptServiceTest {

    @Test
    void blocksAfterFiveFailuresAndClearsAfterSuccess() {
        LoginAttemptService service = new LoginAttemptService();

        for (int i = 0; i < 4; i++) {
            service.failure("2023001", "127.0.0.1");
        }
        assertFalse(service.blocked("2023001", "127.0.0.1"));

        service.failure("2023001", "127.0.0.1");
        assertTrue(service.blocked("2023001", "127.0.0.1"));

        service.success("2023001", "127.0.0.1");
        assertFalse(service.blocked("2023001", "127.0.0.1"));
    }
}
