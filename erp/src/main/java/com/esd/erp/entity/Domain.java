package com.esd.erp.entity;

import jakarta.persistence.*;

/** Programme such as M.Tech CSE or iMTech ECE. */
@Entity
@Table(name = "domains")
public class Domain {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "domain_id")
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String code;

    @Column(nullable = false, length = 50)
    private String name;

    @Column(nullable = false)
    private Integer capacity;

    @Column(length = 100)
    private String qualification;

    protected Domain() {
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public Integer getCapacity() { return capacity; }
    public String getQualification() { return qualification; }
}
