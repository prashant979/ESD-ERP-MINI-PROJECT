package com.esd.erp.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * A student's application to an offer (8.5) and its selection (8.6).
 * appliedAt == null means the student was selected directly without applying.
 */
@Entity
@Table(name = "placement_students",
        uniqueConstraints = @UniqueConstraint(columnNames = {"placement_id", "student_id"}))
public class PlacementStudent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "placement_id", nullable = false)
    private Placement placement;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @Column(name = "cv_path")
    private String cvPath;

    @Column(length = 500)
    private String about;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, columnDefinition = "VARCHAR(20)")
    private ApplicationStatus status;

    @Column(name = "applied_at")
    private LocalDateTime appliedAt;

    @Column(name = "selected_at")
    private LocalDateTime selectedAt;

    @Column(length = 500)
    private String comments;

    protected PlacementStudent() {
    }

    /** Creates a direct selection for a student who never applied. */
    public static PlacementStudent directSelection(Placement placement, Student student, String comments) {
        PlacementStudent ps = new PlacementStudent();
        ps.placement = placement;
        ps.student = student;
        ps.status = ApplicationStatus.SELECTED;
        ps.selectedAt = LocalDateTime.now();
        ps.comments = comments;
        return ps;
    }

    public void select(String comments) {
        this.status = ApplicationStatus.SELECTED;
        this.selectedAt = LocalDateTime.now();
        if (comments != null && !comments.isBlank()) {
            this.comments = comments;
        }
    }

    public void unselect() {
        this.status = ApplicationStatus.APPLIED;
        this.selectedAt = null;
    }

    public boolean hasApplied() {
        return appliedAt != null;
    }

    public Long getId() { return id; }
    public Placement getPlacement() { return placement; }
    public Student getStudent() { return student; }
    public String getCvPath() { return cvPath; }
    public String getAbout() { return about; }
    public ApplicationStatus getStatus() { return status; }
    public LocalDateTime getAppliedAt() { return appliedAt; }
    public LocalDateTime getSelectedAt() { return selectedAt; }
    public String getComments() { return comments; }
}
