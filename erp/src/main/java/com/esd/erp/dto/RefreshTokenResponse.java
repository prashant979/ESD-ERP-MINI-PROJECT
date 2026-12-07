package com.esd.erp.dto;

public record RefreshTokenResponse(
        String accessToken,
        String refreshToken,
        long expiresIn
) {}
