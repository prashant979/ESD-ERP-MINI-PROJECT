package com.esd.erp.dto;

import java.math.BigDecimal;
import java.util.List;

/** One row on the offers list page. Empty domains/specialisations = open to all. */
public record OfferSummaryResponse(
        Long id,
        String organisationName,
        String profile,
        int intake,
        BigDecimal minimumGrade,
        List<LookupResponse> domains,
        List<LookupResponse> specialisations,
        long eligibleCount,
        long appliedCount,
        long selectedCount,
        long remainingSeats
) {
}
