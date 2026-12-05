package com.esd.erp.dto;

import com.esd.erp.entity.Employee;

public record EmployeeResponse(
        Long id,
        String fullName,
        String email,
        String title,
        String department,
        String role,
        String pictureUrl
) {
    public static EmployeeResponse from(Employee e, String pictureUrl) {
        return new EmployeeResponse(
                e.getId(),
                e.getFullName(),
                e.getEmail(),
                e.getTitle(),
                e.getDepartment().getName(),
                e.getRole().name(),
                pictureUrl);
    }
}
