package com.esd.erp.security;

import com.esd.erp.TestData;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** IDs JW-xx match the test case sheet. */
class JwtServiceTest {

    private final JwtService jwtService = new JwtService(TestData.JWT_SECRET, 3600, 3600);

    @Test
    @DisplayName("JW-01 token carries email, role, department, employee id and a unique jti")
    void claims() {
        String token = jwtService.generateToken(TestData.outreachAdmin());
        Claims c = jwtService.parseToken(token);

        assertThat(c.getSubject()).isEqualTo("admin@gmail.com");
        assertThat(c.get(JwtService.ROLE_CLAIM, String.class)).isEqualTo("ADMIN");
        assertThat(c.get(JwtService.DEPARTMENT_CLAIM, String.class)).isEqualTo("Outreach");
        assertThat(c.get(JwtService.EMPLOYEE_ID_CLAIM, Long.class)).isEqualTo(1L);
        assertThat(c.getId()).isNotBlank();
        assertThat(c.getExpiration()).isAfter(c.getIssuedAt());
    }

    @Test
    @DisplayName("JW-02 two tokens for the same user have different jti")
    void uniqueJti() {
        String a = jwtService.generateToken(TestData.outreachAdmin());
        String b = jwtService.generateToken(TestData.outreachAdmin());
        assertThat(jwtService.parseToken(a).getId()).isNotEqualTo(jwtService.parseToken(b).getId());
    }

    @Test
    @DisplayName("JW-03 tampered token is rejected")
    void tampered() {
        String token = jwtService.generateToken(TestData.outreachUser());
        String tampered = token.substring(0, token.length() - 3) + (token.endsWith("abc") ? "xyz" : "abc");
        assertThatThrownBy(() -> jwtService.parseToken(tampered)).isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("JW-04 expired token is rejected")
    void expired() {
        JwtService shortLived = new JwtService(TestData.JWT_SECRET, -10, 3600);   // already expired
        String token = shortLived.generateToken(TestData.outreachUser());
        assertThatThrownBy(() -> jwtService.parseToken(token)).isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    @DisplayName("JW-05 token signed with another secret is rejected")
    void otherSecret() {
        JwtService other = new JwtService("b3RoZXItc2VjcmV0LWtleS1mb3ItdGVzdGluZy1vbmx5LTEyMzQ1Ng==", 3600, 3600);
        String token = other.generateToken(TestData.outreachAdmin());
        assertThatThrownBy(() -> jwtService.parseToken(token)).isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("JW-06 the token never contains a password")
    void noPasswordInToken() {
        Claims c = jwtService.parseToken(jwtService.generateToken(TestData.outreachAdmin()));
        assertThat(c.keySet()).noneMatch(k -> k.toLowerCase().contains("password"));
    }
}
