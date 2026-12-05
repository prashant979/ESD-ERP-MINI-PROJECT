package com.esd.erp.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "organisations")
public class Organisation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "organisation_id")
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    private String address;

    @Column(name = "hr_name", length = 100)
    private String hrName;

    @Column(name = "hr_email", length = 100)
    private String hrEmail;

    @Column(name = "hr_phone", length = 20)
    private String hrPhone;

    protected Organisation() {
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getAddress() { return address; }
    public String getHrName() { return hrName; }
    public String getHrEmail() { return hrEmail; }
    public String getHrPhone() { return hrPhone; }
}
