package com.esd.erp.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/** IDs TD-xx match the test case sheet. */
class TokenDenylistTest {

    private final TokenDenylist denylist = new TokenDenylist();

    @Test
    @DisplayName("TD-01 revoked jti is reported as revoked; others are not")
    void revoke() {
        denylist.revoke("jti-1", Instant.now().plusSeconds(60));
        assertThat(denylist.isRevoked("jti-1")).isTrue();
        assertThat(denylist.isRevoked("jti-2")).isFalse();
        assertThat(denylist.isRevoked(null)).isFalse();
    }

    @Test
    @DisplayName("TD-02 expired entries are cleaned up")
    void cleanExpired() {
        denylist.revoke("old", Instant.now().minusSeconds(5));
        denylist.cleanExpired();
        assertThat(denylist.isRevoked("old")).isFalse();
    }
}
