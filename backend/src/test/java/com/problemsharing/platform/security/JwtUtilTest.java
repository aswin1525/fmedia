package com.problemsharing.platform.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtUtilTest {

    private static final String SECRET = "a-test-secret-that-is-at-least-32-bytes";

    private final JwtUtil jwtUtil = new JwtUtil(SECRET);

    @Test
    void readsBackTheUserIdFromItsOwnToken() {
        assertThat(jwtUtil.extractUserId(jwtUtil.generateToken(42L))).contains(42L);
    }

    @Test
    void tokensStayValidAfterARestartWithTheSameSecret() {
        String token = jwtUtil.generateToken(42L);

        assertThat(new JwtUtil(SECRET).extractUserId(token)).contains(42L);
    }

    @Test
    void rejectsATokenSignedWithAnotherSecret() {
        String forged = new JwtUtil("another-secret-that-is-also-32-bytes-long").generateToken(42L);

        assertThat(jwtUtil.extractUserId(forged)).isEmpty();
    }

    @Test
    void rejectsAnExpiredToken() {
        String expired = Jwts.builder()
                .setSubject("42")
                .setExpiration(new Date(System.currentTimeMillis() - 1000))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();

        assertThat(jwtUtil.extractUserId(expired)).isEmpty();
    }

    @Test
    void rejectsTextThatIsNotAToken() {
        assertThat(jwtUtil.extractUserId("not-a-token")).isEmpty();
        assertThat(jwtUtil.extractUserId("")).isEmpty();
    }

    @Test
    void refusesToStartWithAShortSecret() {
        assertThatThrownBy(() -> new JwtUtil("too-short"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
    }
}
