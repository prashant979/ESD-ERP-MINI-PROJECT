package com.esd.erp.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record SelectionRequest(
        @NotEmpty(message = "Select at least one student")
        @Size(max = 100, message = "Cannot select more than 100 students at once")
        List<@NotNull Long> studentIds,

        @Size(max = 500, message = "Comments must be at most 500 characters")
        String comments
) {
}
