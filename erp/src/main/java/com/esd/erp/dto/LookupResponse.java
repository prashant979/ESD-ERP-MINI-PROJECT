package com.esd.erp.dto;

import com.esd.erp.entity.Domain;
import com.esd.erp.entity.Specialisation;

/** Small id/code/name item used for dropdowns and labels. */
public record LookupResponse(Long id, String code, String name) {

    public static LookupResponse from(Domain d) {
        return d == null ? null : new LookupResponse(d.getId(), d.getCode(), d.getName());
    }

    public static LookupResponse from(Specialisation s) {
        return s == null ? null : new LookupResponse(s.getId(), s.getCode(), s.getName());
    }
}
