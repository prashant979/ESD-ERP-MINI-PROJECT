package com.esd.erp;

import com.esd.erp.entity.*;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Builds entity objects for tests. Entities have protected constructors and no setters
 * (on purpose), so fields are set by reflection here, in test code only.
 */
public final class TestData {

    public static final String JWT_SECRET = "c3VwZXItc2VjcmV0LWtleS1mb3ItYWNhZGVtaWMtZXJwLXByb2plY3QtMjAyNg==";

    private TestData() {
    }

    private static <T> T create(Class<T> type) {
        return BeanUtils.instantiateClass(type);
    }

    private static void set(Object target, String field, Object value) {
        ReflectionTestUtils.setField(target, field, value);
    }

    // ---------- HR ----------
    public static Department department(long id, String name) {
        Department d = new Department(name, 10);
        set(d, "id", id);
        return d;
    }

    public static Employee employee(long id, String email, Role role, Department dept) {
        Employee e = create(Employee.class);
        set(e, "id", id);
        set(e, "firstName", "Test");
        set(e, "lastName", "User" + id);
        set(e, "email", email);
        set(e, "title", "Officer");
        set(e, "role", role);
        set(e, "department", dept);
        return e;
    }

    public static Employee outreachAdmin() {
        return employee(1, "admin@gmail.com", Role.ADMIN, department(3, Department.OUTREACH));
    }

    public static Employee outreachUser() {
        return employee(2, "user@gmail.com", Role.USER, department(3, Department.OUTREACH));
    }

    // ---------- Academics ----------
    public static Domain domain(long id, String code) {
        Domain d = create(Domain.class);
        set(d, "id", id);
        set(d, "code", code);
        set(d, "name", code);
        set(d, "capacity", 60);
        return d;
    }

    public static Specialisation spec(long id, String code) {
        Specialisation s = create(Specialisation.class);
        set(s, "id", id);
        set(s, "code", code);
        set(s, "name", code);
        return s;
    }

    public static Student student(long id, String roll, Domain domain, Specialisation spec, String cgpa) {
        Student s = create(Student.class);
        set(s, "id", id);
        set(s, "rollNumber", roll);
        set(s, "firstName", "Student");
        set(s, "lastName", roll);
        set(s, "email", roll.toLowerCase() + "@iiitb.ac.in");
        set(s, "cgpa", cgpa == null ? null : new BigDecimal(cgpa));
        set(s, "totalCredits", 40);
        set(s, "graduationYear", 2027);
        set(s, "domain", domain);
        set(s, "specialisation", spec);
        return s;
    }

    // ---------- Placement ----------
    public static Organisation organisation(long id, String name) {
        Organisation o = create(Organisation.class);
        set(o, "id", id);
        set(o, "name", name);
        return o;
    }

    /** Empty domains/specs lists = open to all; null minGrade = no cut-off. */
    public static Placement placement(long id, Organisation org, int intake, String minGrade,
                                      List<Domain> domains, List<Specialisation> specs) {
        Placement p = create(Placement.class);
        set(p, "id", id);
        set(p, "organisation", org);
        set(p, "profile", "Software Engineer");
        set(p, "description", "Test offer");
        set(p, "intake", intake);
        set(p, "minimumGrade", minGrade == null ? null : new BigDecimal(minGrade));
        set(p, "createdAt", LocalDateTime.of(2026, 11, 1, 10, 0));
        set(p, "domains", new LinkedHashSet<>(domains));
        set(p, "specialisations", new LinkedHashSet<>(specs));
        return p;
    }

    public static PlacementStudent application(long id, Placement p, Student s, ApplicationStatus status,
                                               boolean applied, String cvPath) {
        PlacementStudent ps = create(PlacementStudent.class);
        set(ps, "id", id);
        set(ps, "placement", p);
        set(ps, "student", s);
        set(ps, "status", status);
        set(ps, "appliedAt", applied ? LocalDateTime.of(2026, 11, 15, 9, 0) : null);
        set(ps, "selectedAt", status == ApplicationStatus.SELECTED ? LocalDateTime.of(2026, 11, 20, 9, 0) : null);
        set(ps, "cvPath", cvPath);
        return ps;
    }
}
