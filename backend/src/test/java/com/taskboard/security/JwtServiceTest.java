package com.taskboard.security;

import com.taskboard.user.User;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET = "test-taskboard-jwt-secret-key-at-least-32-bytes";
    private static final String OTHER_SECRET = "other-taskboard-jwt-secret-key-at-least-32-bytes";
    private static final long EXPIRATION_MS = 3_600_000L;

    @Test
    void generateAndValidateTokenSuccessfully() {
        JwtService jwtService = new JwtService(new JwtProperties(SECRET, EXPIRATION_MS));
        User user = createUser(1L, "alice@example.com", "Alice Nguyen");
        User otherUser = createUser(2L, "bob@example.com", "Bob Tran");

        String token = jwtService.generateToken(user);

        assertThat(jwtService.getExpirationSeconds()).isEqualTo(3600L);
        assertThat(jwtService.extractEmail(token)).isEqualTo("alice@example.com");
        assertThat(jwtService.isTokenValid(token, new CustomUserDetails(user))).isTrue();
        assertThat(jwtService.isTokenValid(token, new CustomUserDetails(otherUser))).isFalse();
    }

    @Test
    void rejectTokenSignedWithDifferentSecret() {
        JwtService jwtService = new JwtService(new JwtProperties(SECRET, EXPIRATION_MS));
        JwtService otherJwtService = new JwtService(new JwtProperties(OTHER_SECRET, EXPIRATION_MS));
        User user = createUser(1L, "alice@example.com", "Alice Nguyen");

        String forgedToken = otherJwtService.generateToken(user);

        assertThat(jwtService.isTokenValid(forgedToken, new CustomUserDetails(user))).isFalse();
    }

    @Test
    void rejectExpiredToken() {
        JwtService jwtService = new JwtService(new JwtProperties(SECRET, EXPIRATION_MS));
        User user = createUser(1L, "alice@example.com", "Alice Nguyen");
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));

        String expiredToken = Jwts.builder()
                .subject(user.getEmail())
                .claim("uid", user.getId())
                .issuedAt(Date.from(Instant.now().minusSeconds(120)))
                .expiration(Date.from(Instant.now().minusSeconds(60)))
                .signWith(key, Jwts.SIG.HS256)
                .compact();

        assertThat(jwtService.isTokenValid(expiredToken, new CustomUserDetails(user))).isFalse();
    }

    @Test
    void failFastWhenSecretTooShort() {
        assertThatThrownBy(() -> new JwtService(new JwtProperties("short-secret", EXPIRATION_MS)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("32 bytes");
    }

    private User createUser(Long id, String email, String fullName) {
        User user = new User();
        user.setId(id);
        user.setEmail(email);
        user.setPasswordHash("hashed");
        user.setFullName(fullName);
        return user;
    }
}
