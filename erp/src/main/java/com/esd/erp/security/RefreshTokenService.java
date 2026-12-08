
package com.esd.erp.security;

import com.esd.erp.entity.Employee;
import com.esd.erp.entity.RefreshToken;
import com.esd.erp.repository.RefreshTokenRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class RefreshTokenService {

    private final RefreshTokenRepository repository;
    private final long refreshExpirationSeconds;

    private final SecureRandom secureRandom = new SecureRandom();

    public RefreshTokenService(
            RefreshTokenRepository repository,
            @Value("${jwt.refresh-expiration-seconds}")
            long refreshExpirationSeconds) {

        this.repository = repository;
        this.refreshExpirationSeconds = refreshExpirationSeconds;
    }

 // RefreshTokenService
    @Transactional
    public void revoke(String rawToken) {
        repository.findByTokenHash(hashToken(rawToken))
                  .ifPresent(t -> t.setRevoked(true));
    }
    
    // Generate a cryptographically secure random token
    private String generateRandomToken() {

        byte[] randomBytes = new byte[64];
        secureRandom.nextBytes(randomBytes);

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);
    }

    // Hash token using SHA-256
    private String hashToken(String token) {

        try {
            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    token.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (Exception e) {
            throw new IllegalStateException(
                    "Unable to hash refresh token", e
            );
        }
    }

    // Create and persist refresh token
    @Transactional
    public String createRefreshToken(Employee employee) {

        String rawToken = generateRandomToken();

        RefreshToken refreshToken = new RefreshToken();

        refreshToken.setTokenHash(hashToken(rawToken));
        refreshToken.setEmployee(employee);
        refreshToken.setCreatedAt(Instant.now());
        refreshToken.setExpiryDate(
                Instant.now().plusSeconds(refreshExpirationSeconds)
        );
        refreshToken.setRevoked(false);

        repository.save(refreshToken);

        // Return raw token only once to the caller
        return rawToken;
    }

    // Validate refresh token
    @Transactional(readOnly = true)
    public RefreshToken validateRefreshToken(String rawToken) {

        String tokenHash = hashToken(rawToken);

        RefreshToken refreshToken = repository
                .findByTokenHash(tokenHash)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Invalid refresh token"
                        )
                );

        if (refreshToken.isRevoked()) {
            throw new IllegalArgumentException(
                    "Refresh token has been revoked"
            );
        }

        if (refreshToken.getExpiryDate().isBefore(Instant.now())) {
            throw new IllegalArgumentException(
                    "Refresh token has expired"
            );
        }

        return refreshToken;
    }

    // Revoke refresh token
    @Transactional
    public void revokeRefreshToken(RefreshToken refreshToken) {
        refreshToken.setRevoked(true);
        repository.save(refreshToken);
    }
    
    @Transactional
    public RotationResult rotateRefreshToken(String rawToken) {

        RefreshToken oldToken = repository
                .findByTokenHash(hashToken(rawToken))
                .orElseThrow(() ->
                        new IllegalArgumentException("Invalid refresh token")
                );

        if (oldToken.isRevoked()) {
            throw new IllegalArgumentException("Refresh token revoked");
        }

        if (!oldToken.getExpiryDate().isAfter(Instant.now())) {
            throw new IllegalArgumentException("Refresh token expired");
        }

        Employee employee = oldToken.getEmployee();

        // Revoke old refresh token
        oldToken.setRevoked(true);

        // Generate new refresh token
        String newRawToken = generateRandomToken();

        RefreshToken newToken = new RefreshToken();
        newToken.setTokenHash(hashToken(newRawToken));
        newToken.setEmployee(employee);
        newToken.setCreatedAt(Instant.now());
        newToken.setExpiryDate(
                Instant.now().plusSeconds(refreshExpirationSeconds)
        );
        newToken.setRevoked(false);

        repository.save(newToken);

        return new RotationResult(employee, newRawToken);
    }

    public record RotationResult(
            Employee employee,
            String refreshToken
    ) {}
}
