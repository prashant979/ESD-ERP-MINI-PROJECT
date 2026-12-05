package com.esd.erp.service;

import com.esd.erp.dto.*;
import com.esd.erp.entity.*;
import com.esd.erp.exception.ConflictException;
import com.esd.erp.exception.ResourceNotFoundException;
import com.esd.erp.repository.PlacementRepository;
import com.esd.erp.repository.PlacementStudentRepository;
import com.esd.erp.repository.StudentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Business logic for use case 8.6 Placement Student Selection.
 *
 * Eligibility rule for an offer P and a student S:
 *   (P has no domain rule         OR S.domain IN P.domains)
 *   AND (P has no specialisation rule OR S.specialisation IN P.specialisations)
 *   AND (P.minimumGrade IS NULL    OR S.cgpa >= P.minimumGrade)
 */
@Service
public class PlacementService {

    private static final Logger log = LoggerFactory.getLogger(PlacementService.class);

    /** Dummy id list used when an offer has no rule, because "IN ()" is not valid SQL. */
    private static final List<Long> NO_IDS = List.of(-1L);

    private final PlacementRepository placementRepository;
    private final PlacementStudentRepository placementStudentRepository;
    private final StudentRepository studentRepository;
    private final boolean oneOfferPerStudent;
    private final Path cvStorageDir;

    public PlacementService(PlacementRepository placementRepository,
                            PlacementStudentRepository placementStudentRepository,
                            StudentRepository studentRepository,
                            @Value("${app.placement.one-offer-per-student:true}") boolean oneOfferPerStudent,
                            @Value("${app.cv.storage-dir:./uploads/cvs}") String cvStorageDir) {
        this.placementRepository = placementRepository;
        this.placementStudentRepository = placementStudentRepository;
        this.studentRepository = studentRepository;
        this.oneOfferPerStudent = oneOfferPerStudent;
        this.cvStorageDir = Paths.get(cvStorageDir).toAbsolutePath().normalize();
        log.info("CV storage folder: {}", this.cvStorageDir);
    }

    // ------------------------------------------------------------------
    //  Offers
    // ------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<OfferSummaryResponse> listOffers() {
        return placementRepository.findAllWithDetails().stream()
                .map(p -> {
                    Counts c = counts(p);
                    return new OfferSummaryResponse(
                            p.getId(),
                            p.getOrganisation().getName(),
                            p.getProfile(),
                            p.getIntake(),
                            p.getMinimumGrade(),
                            domainsOf(p),
                            specialisationsOf(p),
                            c.eligible, c.applied, c.selected,
                            Math.max(0, p.getIntake() - c.selected));
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public OfferDetailResponse getOffer(Long placementId) {
        Placement p = loadOffer(placementId);
        Counts c = counts(p);
        return new OfferDetailResponse(
                p.getId(),
                p.getProfile(),
                p.getDescription(),
                p.getIntake(),
                p.getMinimumGrade(),
                p.getCreatedAt(),
                OrganisationResponse.from(p.getOrganisation()),
                domainsOf(p),
                specialisationsOf(p),
                c.eligible, c.applied, c.selected,
                Math.max(0, p.getIntake() - c.selected));
    }

    // ------------------------------------------------------------------
    //  Student lists
    // ------------------------------------------------------------------

    /** Eligible tab: every student who satisfies the offer's rules, plus UI filters. */
    @Transactional(readOnly = true)
    public List<StudentRowResponse> eligibleStudents(Long placementId, StudentFilter filter) {
        Placement p = loadOffer(placementId);
        List<Student> students = queryEligible(p, filter);

        Map<Long, PlacementStudent> applications = placementStudentRepository.findByPlacementId(placementId)
                .stream()
                .collect(Collectors.toMap(ps -> ps.getStudent().getId(), Function.identity()));
        Map<Long, String> elsewhere = selectedElsewhere(
                students.stream().map(Student::getId).toList(), placementId);

        return students.stream()
                .map(s -> toRow(s, applications.get(s.getId()), true, elsewhere.get(s.getId())))
                .toList();
    }

    /** Applied tab: every student who applied, with a flag showing if they are still eligible. */
    @Transactional(readOnly = true)
    public List<StudentRowResponse> appliedStudents(Long placementId, StudentFilter filter) {
        Placement p = loadOffer(placementId);
        List<PlacementStudent> applicants = placementStudentRepository.findApplicants(
                placementId,
                filter.minGrade(),
                filter.domainId(),
                filter.specialisationId(),
                filter.status(),
                likePattern(filter.search()));

        Map<Long, String> elsewhere = selectedElsewhere(
                applicants.stream().map(ps -> ps.getStudent().getId()).toList(), placementId);

        return applicants.stream()
                .map(ps -> toRow(ps.getStudent(), ps, isEligible(p, ps.getStudent()),
                        elsewhere.get(ps.getStudent().getId())))
                .toList();
    }

    // ------------------------------------------------------------------
    //  Selection
    // ------------------------------------------------------------------

    /**
     * Selects one or more students for an offer. All-or-nothing: if any student
     * fails a rule, nothing is saved and a 409 explains why.
     */
    @Transactional
    public SelectionResponse selectStudents(Long placementId, SelectionRequest request) {
        // 1. Lock the offer row so concurrent selections cannot exceed the intake.
        placementRepository.findByIdForUpdate(placementId)
                .orElseThrow(() -> new ResourceNotFoundException("Offer not found: " + placementId));
        Placement p = loadOffer(placementId); // same persistence context; also loads domains/specialisations

        // 2. Load the requested students (duplicates removed, order kept).
        List<Long> ids = new ArrayList<>(new LinkedHashSet<>(request.studentIds()));
        Map<Long, Student> students = studentRepository.findAllWithDetailsByIdIn(ids).stream()
                .collect(Collectors.toMap(Student::getId, Function.identity()));
        List<Long> missing = ids.stream().filter(id -> !students.containsKey(id)).toList();
        if (!missing.isEmpty()) {
            throw new ResourceNotFoundException("Student(s) not found: " + missing);
        }

        // 3. Validate every student before changing anything.
        Map<Long, PlacementStudent> applications = placementStudentRepository.findByPlacementId(placementId)
                .stream()
                .collect(Collectors.toMap(ps -> ps.getStudent().getId(), Function.identity()));
        Map<Long, String> elsewhere = oneOfferPerStudent ? selectedElsewhere(ids, placementId) : Map.of();

        List<String> problems = new ArrayList<>();
        for (Long id : ids) {
            Student s = students.get(id);
            PlacementStudent existing = applications.get(id);
            if (existing != null && existing.getStatus() == ApplicationStatus.SELECTED) {
                problems.add(s.getRollNumber() + " is already selected for this offer");
            } else if (!isEligible(p, s)) {
                problems.add(s.getRollNumber() + " is not eligible for this offer");
            } else if (elsewhere.containsKey(id)) {
                problems.add(s.getRollNumber() + " is already selected by " + elsewhere.get(id));
            }
        }
        if (!problems.isEmpty()) {
            throw new ConflictException(String.join("; ", problems));
        }

        // 4. Intake check.
        long alreadySelected = placementStudentRepository.countByPlacementIdAndStatus(
                placementId, ApplicationStatus.SELECTED);
        long seatsLeft = p.getIntake() - alreadySelected;
        if (ids.size() > seatsLeft) {
            throw new ConflictException(seatsLeft <= 0
                    ? "Intake is full (" + p.getIntake() + " of " + p.getIntake() + " selected)"
                    : "Only " + seatsLeft + " seat(s) left but " + ids.size() + " student(s) chosen");
        }

        // 5. Save: update the application, or create a direct selection if the student never applied.
        List<String> rolls = new ArrayList<>();
        for (Long id : ids) {
            PlacementStudent existing = applications.get(id);
            if (existing != null) {
                existing.select(request.comments());
            } else {
                placementStudentRepository.save(
                        PlacementStudent.directSelection(p, students.get(id), request.comments()));
            }
            rolls.add(students.get(id).getRollNumber());
        }

        long total = alreadySelected + ids.size();
        log.info("Offer {}: selected {}", placementId, rolls);
        return new SelectionResponse(ids.size(), total, p.getIntake() - total, rolls);
    }

    /** Undo a selection: back to APPLIED if the student applied, otherwise remove the row. */
    @Transactional
    public void unselectStudent(Long placementId, Long studentId) {
        placementRepository.findByIdForUpdate(placementId)
                .orElseThrow(() -> new ResourceNotFoundException("Offer not found: " + placementId));
        PlacementStudent ps = placementStudentRepository.findByPlacementIdAndStudentId(placementId, studentId)
                .filter(x -> x.getStatus() == ApplicationStatus.SELECTED)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Student " + studentId + " is not selected for offer " + placementId));
        if (ps.hasApplied()) {
            ps.unselect();
        } else {
            placementStudentRepository.delete(ps);
        }
        log.info("Offer {}: unselected student {}", placementId, studentId);
    }

    // ------------------------------------------------------------------
    //  CV
    // ------------------------------------------------------------------

    /**
     * Resolves the CV file of an application. The stored path is relative to app.cv.storage-dir;
     * paths that try to escape that folder (e.g. "../") are rejected.
     */
    @Transactional(readOnly = true)
    public CvFile getCv(Long placementId, Long applicationId) {
        PlacementStudent ps = placementStudentRepository.findById(applicationId)
                .filter(x -> x.getPlacement().getId().equals(placementId))
                .orElseThrow(() -> new ResourceNotFoundException("Application not found: " + applicationId));
        if (ps.getCvPath() == null || ps.getCvPath().isBlank()) {
            throw new ResourceNotFoundException("No CV uploaded for this application");
        }
        Path file = cvStorageDir.resolve(ps.getCvPath()).normalize();
        if (!file.startsWith(cvStorageDir) || !Files.isRegularFile(file)) {
            throw new ResourceNotFoundException("CV file not found on server");
        }
        return new CvFile(file, ps.getStudent().getRollNumber() + "_CV.pdf");
    }

    public record CvFile(Path path, String downloadName) {
    }

    // ------------------------------------------------------------------
    //  Helpers
    // ------------------------------------------------------------------

    /** Same rule as the JPQL query, used for single students (applicants, selection). */
    public static boolean isEligible(Placement p, Student s) {
        boolean domainOk = p.getDomains().isEmpty()
                || p.getDomains().stream().anyMatch(d -> d.getId().equals(s.getDomain().getId()));
        boolean specOk = p.getSpecialisations().isEmpty()
                || (s.getSpecialisation() != null && p.getSpecialisations().stream()
                        .anyMatch(sp -> sp.getId().equals(s.getSpecialisation().getId())));
        boolean gradeOk = p.getMinimumGrade() == null
                || (s.getCgpa() != null && s.getCgpa().compareTo(p.getMinimumGrade()) >= 0);
        return domainOk && specOk && gradeOk;
    }

    private List<Student> queryEligible(Placement p, StudentFilter f) {
        List<Long> domainIds = p.getDomains().stream().map(Domain::getId).toList();
        List<Long> specIds = p.getSpecialisations().stream().map(Specialisation::getId).toList();
        return studentRepository.findEligible(
                domainIds.isEmpty(), domainIds.isEmpty() ? NO_IDS : domainIds,
                specIds.isEmpty(), specIds.isEmpty() ? NO_IDS : specIds,
                p.getMinimumGrade(),
                f.minGrade(), f.domainId(), f.specialisationId(),
                likePattern(f.search()));
    }

    private Placement loadOffer(Long placementId) {
        return placementRepository.findByIdWithDetails(placementId)
                .orElseThrow(() -> new ResourceNotFoundException("Offer not found: " + placementId));
    }

    private Counts counts(Placement p) {
        long eligible = queryEligible(p, StudentFilter.NONE).size();
        long applied = placementStudentRepository.countByPlacementIdAndAppliedAtIsNotNull(p.getId());
        long selected = placementStudentRepository.countByPlacementIdAndStatus(p.getId(), ApplicationStatus.SELECTED);
        return new Counts(eligible, applied, selected);
    }

    /** studentId -> organisation name, for students already SELECTED by another offer. */
    private Map<Long, String> selectedElsewhere(List<Long> studentIds, Long placementId) {
        if (studentIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> map = new HashMap<>();
        for (PlacementStudent ps : placementStudentRepository.findSelectedElsewhere(studentIds, placementId)) {
            map.putIfAbsent(ps.getStudent().getId(), ps.getPlacement().getOrganisation().getName());
        }
        return map;
    }

    private static StudentRowResponse toRow(Student s, PlacementStudent ps, boolean eligible, String elsewhere) {
        return new StudentRowResponse(
                s.getId(),
                s.getRollNumber(),
                s.getFullName(),
                s.getEmail(),
                LookupResponse.from(s.getDomain()),
                LookupResponse.from(s.getSpecialisation()),
                s.getCgpa(),
                s.getGraduationYear(),
                eligible,
                ps != null && ps.hasApplied(),
                ps == null ? null : ps.getId(),
                ps == null ? null : ps.getStatus().name(),
                ps == null ? null : ps.getAppliedAt(),
                ps == null ? null : ps.getSelectedAt(),
                ps == null ? null : ps.getAbout(),
                ps != null && ps.getCvPath() != null && !ps.getCvPath().isBlank(),
                elsewhere);
    }

    private static List<LookupResponse> domainsOf(Placement p) {
        return p.getDomains().stream()
                .sorted(Comparator.comparing(Domain::getId))
                .map(LookupResponse::from)
                .toList();
    }

    private static List<LookupResponse> specialisationsOf(Placement p) {
        return p.getSpecialisations().stream()
                .sorted(Comparator.comparing(Specialisation::getId))
                .map(LookupResponse::from)
                .toList();
    }

    private static String likePattern(String search) {
        return search == null || search.isBlank()
                ? "%"
                : "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
    }

    private record Counts(long eligible, long applied, long selected) {
    }

    /** Optional filters from the UI. Any null value means "don't filter on this". */
    public record StudentFilter(BigDecimal minGrade, Long domainId, Long specialisationId,
                                ApplicationStatus status, String search) {
        public static final StudentFilter NONE = new StudentFilter(null, null, null, null, null);
    }
}
