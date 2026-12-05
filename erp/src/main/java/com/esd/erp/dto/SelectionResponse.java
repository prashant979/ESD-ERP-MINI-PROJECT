package com.esd.erp.dto;

import java.util.List;

public record SelectionResponse(
        int selectedNow,
        long totalSelected,
        long remainingSeats,
        List<String> selectedRollNumbers
) {
}
