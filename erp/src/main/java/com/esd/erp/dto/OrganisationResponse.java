package com.esd.erp.dto;

import com.esd.erp.entity.Organisation;

public record OrganisationResponse(
        Long id,
        String name,
        String address,
        String hrName,
        String hrEmail,
        String hrPhone
) {
    public static OrganisationResponse from(Organisation o) {
        return new OrganisationResponse(o.getId(), o.getName(), o.getAddress(),
                o.getHrName(), o.getHrEmail(), o.getHrPhone());
    }
}
