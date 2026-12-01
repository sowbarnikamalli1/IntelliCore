package com.intellicore.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for JwtTokenProvider.
 * No Spring context needed — pure unit test.
 */
class JwtTokenProviderTest {

    private JwtTokenProvider jwtTokenProvider;
    private static final String TEST_SECRET =
            "TestSecretKeyForJWTThatIsAtLeast256BitsLongForHMAC256AlgorithmToWorkCorrectly";

    @BeforeEach
    void setUp() {
        // 15 minutes access, 7 days refresh
        jwtTokenProvider = new JwtTokenProvider(TEST_SECRET, 900000L, 604800000L);
    }

    @Test
    @DisplayName("Should generate a valid access token")
    void generateToken_shouldReturnValidToken() {
        String token = jwtTokenProvider.generateAccessToken("testuser",
                List.of("ROLE_DEVELOPER"));
        assertThat(token).isNotBlank();
    }

    @Test
    @DisplayName("Should extract username from token")
    void getUsernameFromToken_shouldReturnCorrectUsername() {
        String token = jwtTokenProvider.generateAccessToken("alice",
                List.of("ROLE_ADMIN"));
        String extracted = jwtTokenProvider.getUsernameFromToken(token);
        assertThat(extracted).isEqualTo("alice");
    }

    @Test
    @DisplayName("Should validate a fresh token")
    void validateToken_freshToken_shouldReturnTrue() {
        String token = jwtTokenProvider.generateAccessToken("bob",
                List.of("ROLE_VIEWER"));
        assertThat(jwtTokenProvider.validateToken(token)).isTrue();
    }

    @Test
    @DisplayName("Should reject an invalid/tampered token")
    void validateToken_tamperedToken_shouldReturnFalse() {
        String token = jwtTokenProvider.generateAccessToken("charlie",
                List.of("ROLE_DEVELOPER"));
        // Tamper with the token
        String tampered = token.substring(0, token.length() - 10) + "TAMPERED!!";
        assertThat(jwtTokenProvider.validateToken(tampered)).isFalse();
    }

    @Test
    @DisplayName("Should generate unique refresh token values")
    void generateRefreshToken_shouldBeUnique() {
        String token1 = jwtTokenProvider.generateRefreshTokenValue();
        String token2 = jwtTokenProvider.generateRefreshTokenValue();
        assertThat(token1).isNotEqualTo(token2);
    }
}
