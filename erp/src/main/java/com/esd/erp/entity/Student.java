package com.esd.erp.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "students")
public class Student {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "student_id")
    private Long id;

    @Column(name = "roll_number", nullable = false, unique = true, length = 20)
    private String rollNumber;

    @Column(name = "first_name", nullable = false, length = 50)
    private String firstName;

    @Column(name = "last_name", length = 50)
    private String lastName;

    @Column(nullable = false, unique = true, length = 100)
    private String email;

    @Column(name = "photograph_path")
    private String photographPath;   // file path only, never a BLOB

    @Column(precision = 4, scale = 2)
    private BigDecimal cgpa;

    @Column(name = "total_credits", nullable = false)
    private Integer totalCredits;

    @Column(name = "graduation_year", nullable = false)
    private Integer graduationYear;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "domain_id", nullable = false)
    private Domain domain;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "specialisation_id")
    private Specialisation specialisation;   // may be null

    protected Student() {
    }

    public Long getId() { return id; }
    public String getRollNumber() { return rollNumber; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public String getEmail() { return email; }
    public String getPhotographPath() { return photographPath; }
    public BigDecimal getCgpa() { return cgpa; }
    public Integer getTotalCredits() { return totalCredits; }
    public Integer getGraduationYear() { return graduationYear; }
    public Domain getDomain() { return domain; }
    public Specialisation getSpecialisation() { return specialisation; }

    public String getFullName() {
        return lastName == null || lastName.isBlank() ? firstName : firstName + " " + lastName;
    }
}
