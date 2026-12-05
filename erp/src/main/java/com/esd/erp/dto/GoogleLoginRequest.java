package com.esd.erp.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record GoogleLoginRequest(
        @Schema(description = "ID token (the 'credential') returned by the Google Sign-In button")
        @NotBlank(message = "Google ID token is required")
        @Size(max = 4096, message = "Google ID token is too long")
        String idToken
) {
}
