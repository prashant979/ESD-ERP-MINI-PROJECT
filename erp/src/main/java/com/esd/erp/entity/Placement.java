package com.esd.erp.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * An organisation's offer (use case 8.4).
 * Empty domains / specialisations set = open to all. Null minimumGrade = no grade criteria.
 */
@Entity
@Table(name = "placements")
public class Placement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "placement_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organisation_id", nullable = false)
    private Organisation organisation;

    @Column(nullable = false, length = 100)
    private String profile;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false)
    private Integer intake;

    @Column(name = "minimum_grade", precision = 4, scale = 2)
    private BigDecimal minimumGrade;

    @Column(name = "created_at", nullable = false, updatable = false, insertable = false)
    private LocalDateTime createdAt;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "placement_domains",
            joinColumns = @JoinColumn(name = "placement_id"),
            inverseJoinColumns = @JoinColumn(name = "domain_id"))
    private Set<Domain> domains = new LinkedHashSet<>();

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "placement_specialisations",
            joinColumns = @JoinColumn(name = "placement_id"),
            inverseJoinColumns = @JoinColumn(name = "specialisation_id"))
    private Set<Specialisation> specialisations = new LinkedHashSet<>();

    protected Placement() {
    }

    public Long getId() { return id; }
    public Organisation getOrganisation() { return organisation; }
    public String getProfile() { return profile; }
    public String getDescription() { return description; }
    public Integer getIntake() { return intake; }
    public BigDecimal getMinimumGrade() { return minimumGrade; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public Set<Domain> getDomains() { return domains; }
    public Set<Specialisation> getSpecialisations() { return specialisations; }
}
