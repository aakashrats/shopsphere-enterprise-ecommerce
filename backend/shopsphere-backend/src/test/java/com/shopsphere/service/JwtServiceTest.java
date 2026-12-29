
package com.shopsphere.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private static final String TEST_SECRET =
            "test-secret-key-for-jwt-unit-tests-123456";

    private static final long EXPIRATION = 60_000L;

    private final JwtService jwtService =
            new JwtService(TEST_SECRET, EXPIRATION);

    @Test
    void shouldGenerateValidToken() {
        String token = jwtService.generateToken("test@example.com");

        assertNotNull(token);
        assertTrue(jwtService.isTokenValid(token));
    }

    @Test
    void shouldExtractEmailFromToken() {
        String token = jwtService.generateToken("test@example.com");

        String email = jwtService.extractEmail(token);

        assertEquals("test@example.com", email);
    }

    @Test
    void shouldRejectExpiredToken() {
        JwtService expiredJwtService =
                new JwtService(TEST_SECRET, -1_000L);

        String token =
                expiredJwtService.generateToken("test@example.com");

        assertFalse(jwtService.isTokenValid(token));
    }

    @Test
    void shouldRejectTokenWithInvalidSignature() {
        JwtService anotherJwtService = new JwtService(
                "another-test-secret-key-for-jwt-tests-987654",
                EXPIRATION
        );

        String token =
                anotherJwtService.generateToken("test@example.com");

        assertFalse(jwtService.isTokenValid(token));
    }

    @Test
    void shouldRejectMalformedToken() {
        assertFalse(jwtService.isTokenValid("invalid.jwt.token"));
    }
}
