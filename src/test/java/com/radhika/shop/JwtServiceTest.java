package com.radhika.shop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.radhika.shop.security.JwtService;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-that-is-at-least-32-characters-long";

    @Test
    void tokenRoundTripReturnsEmail() {
        JwtService jwt = new JwtService(SECRET, 60);
        assertEquals("a@b.com", jwt.extractEmail(jwt.generateToken("a@b.com", "OWNER")));
    }

    @Test
    void tamperedTokenIsRejected() {
        JwtService jwt = new JwtService(SECRET, 60);
        String token = jwt.generateToken("a@b.com", "OWNER");
        String[] parts = token.split("\\.");
        char[] payload = parts[1].toCharArray();
        payload[0] = payload[0] == 'a' ? 'b' : 'a';
        String tampered = parts[0] + "." + new String(payload) + "." + parts[2];
        assertThrows(JwtException.class, () -> jwt.extractEmail(tampered));
    }

    @Test
    void expiredTokenIsRejected() {
        JwtService jwt = new JwtService(SECRET, -1);
        String token = jwt.generateToken("a@b.com", "CASHIER");
        assertThrows(JwtException.class, () -> jwt.extractEmail(token));
    }
}
