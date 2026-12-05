package com.esd.erp.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OfferDetailResponse(
        Long id,
        String profile,
        String description,
        int intake,
        BigDecimal minimumGrade,
        LocalDateTime createdAt,
        OrganisationResponse organisation,
        List<LookupResponse> domains,
        List<LookupResponse> specialisations,
        long eligibleCount,
        long appliedCount,
        long selectedCount,
        long remainingSeats
) {
}
