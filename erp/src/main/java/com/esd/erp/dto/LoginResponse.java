package com.esd.erp.dto;

public record LoginResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        EmployeeResponse employee
) {
}
