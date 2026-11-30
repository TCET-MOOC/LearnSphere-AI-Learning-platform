package com.learnsphere.payments;

import com.learnsphere.payments.security.JwtService;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * H-02: the payments service accepts only access tokens the backend issued for the web client —
 * issuer {@code learnsphere}, audience {@code learnsphere-web} — as the backend itself requires
 * (W1-04). Before, any token signed with the shared secret was accepted, whatever it was minted for.
 */
class JwtIssuerAudienceTests {

    private static final String SECRET = "unit-test-secret-0123456789-abcdefghijklmnopqrstuvwxyz";
    private final SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "secret", SECRET);
        ReflectionTestUtils.setField(jwtService, "issuer", "learnsphere");
        ReflectionTestUtils.setField(jwtService, "audience", "learnsphere-web");
    }

    private JwtBuilder base() {
        return Jwts.builder()
                .subject("student@learnsphere.test")
                .claim("userId", 7)
                .claim("roles", List.of("STUDENT"))
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 600_000))
                .signWith(key);
    }

    @Test
    void acceptsTheBackendsWebAccessToken() {
        String token = base().issuer("learnsphere").audience().add("learnsphere-web").and().compact();
        assertThat(jwtService.isTokenValid(token)).isTrue();
        assertThat(jwtService.extractUserId(token)).isEqualTo(7L);
    }

    @Test
    void rejectsAnotherIssuer() {
        String token = base().issuer("someone-else").audience().add("learnsphere-web").and().compact();
        assertThat(jwtService.isTokenValid(token)).isFalse();
        assertThat(jwtService.extractUserId(token)).isNull();
    }

    @Test
    void rejectsAnotherAudience() {
        String token = base().issuer("learnsphere").audience().add("learnsphere-mobile").and().compact();
        assertThat(jwtService.isTokenValid(token)).isFalse();
    }

    @Test
    void rejectsATokenWithoutIssuerOrAudience() {
        assertThat(jwtService.isTokenValid(base().compact())).isFalse();
    }
}
