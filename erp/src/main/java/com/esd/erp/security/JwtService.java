package com.esd.erp.security;

import com.esd.erp.entity.Employee;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

@Service
public class JwtService {

    public static final String ROLE_CLAIM = "role";
    public static final String DEPARTMENT_CLAIM = "department";
    public static final String EMPLOYEE_ID_CLAIM = "employeeId";

    private final SecretKey key;
    private final long expirationSeconds;

    public JwtService(@Value("${jwt.secret}") String secret,
                      @Value("${jwt.expiration-seconds}") long expirationSeconds) {
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
        this.expirationSeconds = expirationSeconds;
    }

    public String generateToken(Employee employee) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(employee.getEmail())
                .claim(ROLE_CLAIM, employee.getRole().name())                 // ADMIN | USER
                .claim(DEPARTMENT_CLAIM, employee.getDepartment().getName())
                .claim(EMPLOYEE_ID_CLAIM, employee.getId())
                .id(UUID.randomUUID().toString())                              // jti, used for logout
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(expirationSeconds)))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    /** Verifies signature + expiry. Throws JwtException / IllegalArgumentException if invalid. */
    public Claims parseToken(String token) throws JwtException {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public long getExpirationSeconds() {
        return expirationSeconds;
    }
}
