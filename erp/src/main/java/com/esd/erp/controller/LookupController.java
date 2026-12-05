package com.esd.erp.controller;

import com.esd.erp.dto.LookupResponse;
import com.esd.erp.repository.DomainRepository;
import com.esd.erp.repository.SpecialisationRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Dropdown values for the filter bar. */
@RestController
@RequestMapping("/api/lookups")
@Tag(name = "3. Lookups", description = "Dropdown values for filters")
public class LookupController {

    private final DomainRepository domainRepository;
    private final SpecialisationRepository specialisationRepository;

    public LookupController(DomainRepository domainRepository,
                            SpecialisationRepository specialisationRepository) {
        this.domainRepository = domainRepository;
        this.specialisationRepository = specialisationRepository;
    }

    @GetMapping("/domains")
    @Operation(summary = "All domains (M.Tech CSE, iMTech ECE ...)")
    @Transactional(readOnly = true)
    public List<LookupResponse> domains() {
        return domainRepository.findAll(Sort.by("id")).stream().map(LookupResponse::from).toList();
    }

    @GetMapping("/specialisations")
    @Operation(summary = "All specialisations (Theory & Systems, Data Science ...)")
    @Transactional(readOnly = true)
    public List<LookupResponse> specialisations() {
        return specialisationRepository.findAll(Sort.by("id")).stream().map(LookupResponse::from).toList();
    }
}
