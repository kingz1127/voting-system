package com.votingapp.auth.internal;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.*;

class InternalServiceTokenValidatorTest {

    private static final String TOKEN = "a".repeat(40);  // 40 chars, passes min length

    @Test
    void acceptsMatchingToken() {
        var validator = new InternalServiceTokenValidator(
                new InternalServiceTokenProperties(TOKEN));
        var req = new MockHttpServletRequest();
        req.addHeader(InternalServiceTokenValidator.HEADER, TOKEN);
        assertTrue(validator.isValid(req));
    }

    @Test
    void rejectsMissingToken() {
        var validator = new InternalServiceTokenValidator(
                new InternalServiceTokenProperties(TOKEN));
        var req = new MockHttpServletRequest();
        assertFalse(validator.isValid(req));
    }

    @Test
    void rejectsWrongToken() {
        var validator = new InternalServiceTokenValidator(
                new InternalServiceTokenProperties(TOKEN));
        var req = new MockHttpServletRequest();
        req.addHeader(InternalServiceTokenValidator.HEADER, "wrong");
        assertFalse(validator.isValid(req));
    }

    @Test
    void failsClosedWhenNotConfigured() {
        var validator = new InternalServiceTokenValidator(
                new InternalServiceTokenProperties(null));
        var req = new MockHttpServletRequest();
        req.addHeader(InternalServiceTokenValidator.HEADER, TOKEN);
        assertFalse(validator.isValid(req));
    }

    @Test
    void rejectsShortConfiguredToken() {
        assertThrows(IllegalArgumentException.class,
                () -> new InternalServiceTokenProperties("short"));
    }
}