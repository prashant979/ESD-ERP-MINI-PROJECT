package com.esd.erp.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * One student row in the Eligible or Applied tab.
 * selectedElsewhere = name of another organisation that already selected this student (or null).
 */
public record StudentRowResponse(
        Long studentId,
        String rollNumber,
        String fullName,
        String email,
        LookupResponse domain,
        LookupResponse specialisation,
        BigDecimal cgpa,
        Integer graduationYear,
        boolean eligible,
        boolean applied,
        Long applicationId,
        String status,
        LocalDateTime appliedAt,
        LocalDateTime selectedAt,
        String about,
        boolean hasCv,
        String selectedElsewhere
) {
}
