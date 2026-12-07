package com.esd.erp.service;

import com.esd.erp.dto.SelectionRequest;
import com.esd.erp.dto.SelectionResponse;
import com.esd.erp.dto.StudentRowResponse;
import com.esd.erp.entity.*;
import com.esd.erp.exception.ConflictException;
import com.esd.erp.exception.ResourceNotFoundException;
import com.esd.erp.repository.PlacementRepository;
import com.esd.erp.repository.PlacementStudentRepository;
import com.esd.erp.repository.StudentRepository;
import com.esd.erp.service.PlacementService.StudentFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static com.esd.erp.TestData.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for the business rules of use case 8.6 (no database, repositories are mocked).
 * Test IDs (UT-xx) match the test case sheet.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PlacementServiceTest {

    @Mock PlacementRepository placementRepository;
    @Mock PlacementStudentRepository placementStudentRepository;
    @Mock StudentRepository studentRepository;

    @TempDir Path cvDir;

    PlacementService service;

    // Reference data similar to the seed script
    Domain mtCse = domain(1, "MT-CSE");
    Domain mtEce = domain(2, "MT-ECE");
    Specialisation ts = spec(1, "TS");
    Specialisation ds = spec(2, "DS");
    Organisation google = organisation(1, "Google India");
    Organisation flipkart = organisation(5, "Flipkart");

    @BeforeEach
    void setUp() {
        service = new PlacementService(placementRepository, placementStudentRepository, studentRepository,
                true, cvDir.toString());
    }

    /** Offer 1: M.Tech CSE only, TS or DS, CGPA >= 8.00, intake 3 (like Google India). */
    private Placement googleOffer() {
        return placement(1, google, 3, "8.00", List.of(mtCse), List.of(ts, ds));
    }

    /** Stubs everything selectStudents() needs. */
    private void stubSelection(Placement offer, List<Student> students, List<PlacementStudent> applications,
                               long alreadySelected, List<PlacementStudent> selectedElsewhere) {
        when(placementRepository.findByIdForUpdate(offer.getId())).thenReturn(Optional.of(offer));
        when(placementRepository.findByIdWithDetails(offer.getId())).thenReturn(Optional.of(offer));
        when(studentRepository.findAllWithDetailsByIdIn(anyCollection())).thenReturn(students);
        when(placementStudentRepository.findByPlacementId(offer.getId())).thenReturn(applications);
        when(placementStudentRepository.countByPlacementIdAndStatus(offer.getId(), ApplicationStatus.SELECTED))
                .thenReturn(alreadySelected);
        when(placementStudentRepository.findSelectedElsewhere(anyCollection(), eq(offer.getId())))
                .thenReturn(selectedElsewhere);
    }

    // =====================================================================
    @Nested
    @DisplayName("Eligibility rule")
    class Eligibility {

        @Test
        @DisplayName("UT-01 student meeting domain, specialisation and grade is eligible")
        void eligibleWhenAllRulesMet() {
            Student s = student(1, "MT2025001", mtCse, ts, "9.10");
            assertThat(PlacementService.isEligible(googleOffer(), s)).isTrue();
        }

        @Test
        @DisplayName("UT-02 CGPA exactly equal to the cut-off is eligible")
        void eligibleAtExactCutOff() {
            Student s = student(2, "MT2025002", mtCse, ds, "8.00");
            assertThat(PlacementService.isEligible(googleOffer(), s)).isTrue();
        }

        @Test
        @DisplayName("UT-03 CGPA below the cut-off is not eligible")
        void notEligibleBelowCutOff() {
            Student s = student(3, "MT2025003", mtCse, ts, "7.99");
            assertThat(PlacementService.isEligible(googleOffer(), s)).isFalse();
        }

        @Test
        @DisplayName("UT-04 wrong domain is not eligible")
        void notEligibleWrongDomain() {
            Student s = student(4, "MT2025006", mtEce, ts, "9.50");
            assertThat(PlacementService.isEligible(googleOffer(), s)).isFalse();
        }

        @Test
        @DisplayName("UT-05 no specialisation when the offer requires one is not eligible")
        void notEligibleWithoutSpecialisation() {
            Student s = student(5, "MT2025005", mtCse, null, "9.50");
            assertThat(PlacementService.isEligible(googleOffer(), s)).isFalse();
        }

        @Test
        @DisplayName("UT-06 offer with no rules is open to every student, even without CGPA or specialisation")
        void openOfferAcceptsEveryone() {
            Placement open = placement(3, organisation(3, "Goldman Sachs"), 5, null, List.of(), List.of());
            Student s = student(6, "IMT2022005", mtEce, null, null);
            assertThat(PlacementService.isEligible(open, s)).isTrue();
        }

        @Test
        @DisplayName("UT-07 missing CGPA is not eligible when the offer has a minimum grade")
        void nullCgpaNotEligibleWithCutOff() {
            Student s = student(7, "MT2025099", mtCse, ts, null);
            assertThat(PlacementService.isEligible(googleOffer(), s)).isFalse();
        }
    }

    // =====================================================================
    @Nested
    @DisplayName("Student lists")
    class Lists {

        @Test
        @DisplayName("UT-08 eligible query receives the offer's rules; empty rules become 'any' flags")
        @SuppressWarnings("unchecked")
        void eligibleQueryUsesOfferRules() {
            Placement open = placement(3, organisation(3, "Goldman Sachs"), 5, null, List.of(), List.of());
            when(placementRepository.findByIdWithDetails(3L)).thenReturn(Optional.of(open));
            when(studentRepository.findEligible(anyBoolean(), anyCollection(), anyBoolean(), anyCollection(),
                    any(), any(), any(), any(), anyString())).thenReturn(List.of());

            service.eligibleStudents(3L, new StudentFilter(new BigDecimal("8.5"), 1L, null, null, " MT2025 "));

            ArgumentCaptor<Collection<Long>> domainIds = ArgumentCaptor.forClass(Collection.class);
            verify(studentRepository).findEligible(eq(true), domainIds.capture(), eq(true), anyCollection(),
                    isNull(), eq(new BigDecimal("8.5")), eq(1L), isNull(), eq("%mt2025%"));
            assertThat(domainIds.getValue()).containsExactly(-1L);   // dummy list, never "IN ()"
        }

        @Test
        @DisplayName("UT-09 eligible rows show application status and 'selected elsewhere'")
        void eligibleRowsAreMappedWithStatus() {
            Placement offer = googleOffer();
            Student applied = student(1, "MT2025001", mtCse, ts, "9.10");
            Student notApplied = student(2, "MT2025002", mtCse, ds, "8.75");
            PlacementStudent app = application(11, offer, applied, ApplicationStatus.APPLIED, true, "MT2025001.pdf");
            PlacementStudent elsewhere = application(50, placement(5, flipkart, 1, "6.5", List.of(), List.of()),
                    notApplied, ApplicationStatus.SELECTED, true, null);

            when(placementRepository.findByIdWithDetails(1L)).thenReturn(Optional.of(offer));
            when(studentRepository.findEligible(anyBoolean(), anyCollection(), anyBoolean(), anyCollection(),
                    any(), any(), any(), any(), anyString())).thenReturn(List.of(applied, notApplied));
            when(placementStudentRepository.findByPlacementId(1L)).thenReturn(List.of(app));
            when(placementStudentRepository.findSelectedElsewhere(anyCollection(), eq(1L))).thenReturn(List.of(elsewhere));

            List<StudentRowResponse> rows = service.eligibleStudents(1L, StudentFilter.NONE);

            assertThat(rows).hasSize(2);
            assertThat(rows.get(0).applied()).isTrue();
            assertThat(rows.get(0).status()).isEqualTo("APPLIED");
            assertThat(rows.get(0).hasCv()).isTrue();
            assertThat(rows.get(1).applied()).isFalse();
            assertThat(rows.get(1).selectedElsewhere()).isEqualTo("Flipkart");
        }

        @Test
        @DisplayName("UT-10 applicant below the cut-off is listed but flagged not eligible")
        void applicantBelowCutOffIsFlagged() {
            Placement offer = googleOffer();
            Student kabir = student(3, "MT2025003", mtCse, ts, "7.60");
            PlacementStudent app = application(3, offer, kabir, ApplicationStatus.APPLIED, true, "MT2025003.pdf");

            when(placementRepository.findByIdWithDetails(1L)).thenReturn(Optional.of(offer));
            when(placementStudentRepository.findApplicants(eq(1L), any(), any(), any(), any(), anyString()))
                    .thenReturn(List.of(app));
            when(placementStudentRepository.findSelectedElsewhere(anyCollection(), eq(1L))).thenReturn(List.of());

            List<StudentRowResponse> rows = service.appliedStudents(1L, StudentFilter.NONE);

            assertThat(rows).singleElement().satisfies(r -> {
                assertThat(r.rollNumber()).isEqualTo("MT2025003");
                assertThat(r.eligible()).isFalse();
                assertThat(r.applied()).isTrue();
            });
        }

        @Test
        @DisplayName("UT-11 unknown offer gives 404")
        void unknownOffer() {
            when(placementRepository.findByIdWithDetails(999L)).thenReturn(Optional.empty());
            assertThatThrownBy(() -> service.getOffer(999L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Offer not found: 999");
        }
    }

    // =====================================================================
    @Nested
    @DisplayName("Selecting students")
    class Selection {

        @Test
        @DisplayName("UT-12 selecting an applicant changes APPLIED to SELECTED")
        void selectApplicant() {
            Placement offer = googleOffer();
            Student s = student(1, "MT2025001", mtCse, ts, "9.10");
            PlacementStudent app = application(11, offer, s, ApplicationStatus.APPLIED, true, "MT2025001.pdf");
            stubSelection(offer, List.of(s), List.of(app), 0, List.of());

            SelectionResponse res = service.selectStudents(1L, new SelectionRequest(List.of(1L), "Cleared interviews"));

            assertThat(res.selectedNow()).isEqualTo(1);
            assertThat(res.totalSelected()).isEqualTo(1);
            assertThat(res.remainingSeats()).isEqualTo(2);
            assertThat(res.selectedRollNumbers()).containsExactly("MT2025001");
            assertThat(app.getStatus()).isEqualTo(ApplicationStatus.SELECTED);
            assertThat(app.getSelectedAt()).isNotNull();
            assertThat(app.getComments()).isEqualTo("Cleared interviews");
            verify(placementStudentRepository, never()).save(any());
        }

        @Test
        @DisplayName("UT-13 eligible student who never applied gets a new SELECTED row (direct selection)")
        void directSelection() {
            Placement offer = googleOffer();
            Student s = student(10, "IMT2022001", mtCse, ts, "8.90");
            stubSelection(offer, List.of(s), List.of(), 0, List.of());

            service.selectStudents(1L, new SelectionRequest(List.of(10L), null));

            ArgumentCaptor<PlacementStudent> saved = ArgumentCaptor.forClass(PlacementStudent.class);
            verify(placementStudentRepository).save(saved.capture());
            assertThat(saved.getValue().getStatus()).isEqualTo(ApplicationStatus.SELECTED);
            assertThat(saved.getValue().getAppliedAt()).isNull();
            assertThat(saved.getValue().getStudent()).isSameAs(s);
        }

        @Test
        @DisplayName("UT-14 not eligible student gives 409")
        void notEligible() {
            Placement offer = googleOffer();
            Student kabir = student(3, "MT2025003", mtCse, ts, "7.60");
            stubSelection(offer, List.of(kabir), List.of(), 0, List.of());

            assertThatThrownBy(() -> service.selectStudents(1L, new SelectionRequest(List.of(3L), null)))
                    .isInstanceOf(ConflictException.class)
                    .hasMessageContaining("MT2025003 is not eligible for this offer");
            verify(placementStudentRepository, never()).save(any());
        }

        @Test
        @DisplayName("UT-15 already selected for this offer gives 409")
        void alreadySelectedHere() {
            Placement offer = googleOffer();
            Student s = student(1, "MT2025001", mtCse, ts, "9.10");
            PlacementStudent app = application(11, offer, s, ApplicationStatus.SELECTED, true, null);
            stubSelection(offer, List.of(s), List.of(app), 1, List.of());

            assertThatThrownBy(() -> service.selectStudents(1L, new SelectionRequest(List.of(1L), null)))
                    .isInstanceOf(ConflictException.class)
                    .hasMessageContaining("already selected for this offer");
        }

        @Test
        @DisplayName("UT-16 student selected by another organisation gives 409 (one offer per student)")
        void selectedElsewhere() {
            Placement offer = placement(3, organisation(3, "Goldman Sachs"), 5, null, List.of(), List.of());
            Student rohan = student(5, "MT2025005", mtCse, null, "6.90");
            Placement flipkartOffer = placement(5, flipkart, 1, "6.50", List.of(mtCse), List.of());
            PlacementStudent atFlipkart = application(19, flipkartOffer, rohan, ApplicationStatus.SELECTED, true, null);
            stubSelection(offer, List.of(rohan), List.of(), 0, List.of(atFlipkart));

            assertThatThrownBy(() -> service.selectStudents(3L, new SelectionRequest(List.of(5L), null)))
                    .isInstanceOf(ConflictException.class)
                    .hasMessageContaining("MT2025005 is already selected by Flipkart");
        }

        @Test
        @DisplayName("UT-17 with one-offer-per-student = false, a placed student can be selected again")
        void selectedElsewhereAllowedWhenRuleOff() {
            service = new PlacementService(placementRepository, placementStudentRepository, studentRepository,
                    false, cvDir.toString());
            Placement offer = placement(3, organisation(3, "Goldman Sachs"), 5, null, List.of(), List.of());
            Student rohan = student(5, "MT2025005", mtCse, null, "6.90");
            stubSelection(offer, List.of(rohan), List.of(), 0, List.of());

            SelectionResponse res = service.selectStudents(3L, new SelectionRequest(List.of(5L), null));

            assertThat(res.selectedNow()).isEqualTo(1);
            verify(placementStudentRepository, never()).findSelectedElsewhere(anyCollection(), anyLong());
        }

        @Test
        @DisplayName("UT-18 intake already full gives 409 'Intake is full'")
        void intakeFull() {
            Placement offer = placement(5, flipkart, 1, "6.50", List.of(mtCse), List.of());
            Student s = student(3, "MT2025003", mtCse, ts, "7.60");
            stubSelection(offer, List.of(s), List.of(), 1, List.of());

            assertThatThrownBy(() -> service.selectStudents(5L, new SelectionRequest(List.of(3L), null)))
                    .isInstanceOf(ConflictException.class)
                    .hasMessageContaining("Intake is full (1 of 1 selected)");
        }

        @Test
        @DisplayName("UT-19 choosing more students than seats left gives 409")
        void moreThanSeatsLeft() {
            Placement offer = googleOffer();
            Student a = student(1, "MT2025001", mtCse, ts, "9.10");
            Student b = student(2, "MT2025002", mtCse, ds, "8.75");
            stubSelection(offer, List.of(a, b), List.of(), 2, List.of());

            assertThatThrownBy(() -> service.selectStudents(1L, new SelectionRequest(List.of(1L, 2L), null)))
                    .isInstanceOf(ConflictException.class)
                    .hasMessageContaining("Only 1 seat(s) left but 2 student(s) chosen");
        }

        @Test
        @DisplayName("UT-20 all-or-nothing: one bad student means nobody is selected")
        void allOrNothing() {
            Placement offer = googleOffer();
            Student good = student(1, "MT2025001", mtCse, ts, "9.10");
            Student bad = student(3, "MT2025003", mtCse, ts, "7.60");
            PlacementStudent goodApp = application(11, offer, good, ApplicationStatus.APPLIED, true, null);
            stubSelection(offer, List.of(good, bad), List.of(goodApp), 0, List.of());

            assertThatThrownBy(() -> service.selectStudents(1L, new SelectionRequest(List.of(1L, 3L), null)))
                    .isInstanceOf(ConflictException.class);
            assertThat(goodApp.getStatus()).isEqualTo(ApplicationStatus.APPLIED);   // unchanged
            verify(placementStudentRepository, never()).save(any());
        }

        @Test
        @DisplayName("UT-21 duplicate ids in the request are counted once")
        void duplicateIds() {
            Placement offer = googleOffer();
            Student s = student(1, "MT2025001", mtCse, ts, "9.10");
            PlacementStudent app = application(11, offer, s, ApplicationStatus.APPLIED, true, null);
            stubSelection(offer, List.of(s), List.of(app), 0, List.of());

            SelectionResponse res = service.selectStudents(1L, new SelectionRequest(List.of(1L, 1L), null));

            assertThat(res.selectedNow()).isEqualTo(1);
        }

        @Test
        @DisplayName("UT-22 unknown student id gives 404")
        void unknownStudent() {
            Placement offer = googleOffer();
            stubSelection(offer, List.of(), List.of(), 0, List.of());

            assertThatThrownBy(() -> service.selectStudents(1L, new SelectionRequest(List.of(9999L), null)))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Student(s) not found: [9999]");
        }

        @Test
        @DisplayName("UT-23 unknown offer gives 404 before anything else happens")
        void unknownOfferOnSelect() {
            when(placementRepository.findByIdForUpdate(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.selectStudents(999L, new SelectionRequest(List.of(1L), null)))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Offer not found: 999");
            verifyNoInteractions(studentRepository);
        }

        @Test
        @DisplayName("UT-24 the offer row is locked (SELECT ... FOR UPDATE) before selecting")
        void offerRowIsLocked() {
            Placement offer = googleOffer();
            Student s = student(1, "MT2025001", mtCse, ts, "9.10");
            stubSelection(offer, List.of(s), List.of(), 0, List.of());

            service.selectStudents(1L, new SelectionRequest(List.of(1L), null));

            var order = inOrder(placementRepository, studentRepository);
            order.verify(placementRepository).findByIdForUpdate(1L);
            order.verify(studentRepository).findAllWithDetailsByIdIn(anyCollection());
        }
    }

    // =====================================================================
    @Nested
    @DisplayName("Undo selection")
    class Unselect {

        @Test
        @DisplayName("UT-25 undo for an applicant puts the status back to APPLIED")
        void undoApplicant() {
            Placement offer = googleOffer();
            Student s = student(1, "MT2025001", mtCse, ts, "9.10");
            PlacementStudent app = application(11, offer, s, ApplicationStatus.SELECTED, true, null);
            when(placementRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(offer));
            when(placementStudentRepository.findByPlacementIdAndStudentId(1L, 1L)).thenReturn(Optional.of(app));

            service.unselectStudent(1L, 1L);

            assertThat(app.getStatus()).isEqualTo(ApplicationStatus.APPLIED);
            assertThat(app.getSelectedAt()).isNull();
            verify(placementStudentRepository, never()).delete(any());
        }

        @Test
        @DisplayName("UT-26 undo for a direct selection deletes the row")
        void undoDirectSelection() {
            Placement offer = googleOffer();
            Student s = student(10, "IMT2022001", mtCse, ts, "8.90");
            PlacementStudent direct = application(30, offer, s, ApplicationStatus.SELECTED, false, null);
            when(placementRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(offer));
            when(placementStudentRepository.findByPlacementIdAndStudentId(1L, 10L)).thenReturn(Optional.of(direct));

            service.unselectStudent(1L, 10L);

            verify(placementStudentRepository).delete(direct);
        }

        @Test
        @DisplayName("UT-27 undo for a student who is not selected gives 404")
        void undoNotSelected() {
            Placement offer = googleOffer();
            Student s = student(2, "MT2025002", mtCse, ds, "8.75");
            PlacementStudent app = application(12, offer, s, ApplicationStatus.APPLIED, true, null);
            when(placementRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(offer));
            when(placementStudentRepository.findByPlacementIdAndStudentId(1L, 2L)).thenReturn(Optional.of(app));

            assertThatThrownBy(() -> service.unselectStudent(1L, 2L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("is not selected for offer 1");
        }
    }

    // =====================================================================
    @Nested
    @DisplayName("CV download")
    class Cv {

        @Test
        @DisplayName("UT-28 existing CV file is returned with a friendly file name")
        void cvFound() throws IOException {
            Files.writeString(cvDir.resolve("MT2025001.pdf"), "%PDF-1.4");
            Placement offer = googleOffer();
            Student s = student(1, "MT2025001", mtCse, ts, "9.10");
            PlacementStudent app = application(11, offer, s, ApplicationStatus.APPLIED, true, "MT2025001.pdf");
            when(placementStudentRepository.findById(11L)).thenReturn(Optional.of(app));

            PlacementService.CvFile cv = service.getCv(1L, 11L);

            assertThat(cv.path()).exists();
            assertThat(cv.downloadName()).isEqualTo("MT2025001_CV.pdf");
        }

        @Test
        @DisplayName("UT-29 path traversal ('../') in cv_path is rejected")
        void pathTraversalBlocked() {
            Placement offer = googleOffer();
            Student s = student(1, "MT2025001", mtCse, ts, "9.10");
            PlacementStudent app = application(11, offer, s, ApplicationStatus.APPLIED, true, "../secret.pdf");
            when(placementStudentRepository.findById(11L)).thenReturn(Optional.of(app));

            assertThatThrownBy(() -> service.getCv(1L, 11L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("CV file not found");
        }

        @Test
        @DisplayName("UT-30 application belonging to another offer gives 404")
        void cvOfOtherOffer() {
            Placement offer = googleOffer();
            Student s = student(1, "MT2025001", mtCse, ts, "9.10");
            PlacementStudent app = application(11, offer, s, ApplicationStatus.APPLIED, true, "MT2025001.pdf");
            when(placementStudentRepository.findById(11L)).thenReturn(Optional.of(app));

            assertThatThrownBy(() -> service.getCv(2L, 11L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Application not found");
        }

        @Test
        @DisplayName("UT-31 application without a CV gives 404")
        void noCvUploaded() {
            Placement offer = googleOffer();
            Student s = student(1, "MT2025001", mtCse, ts, "9.10");
            PlacementStudent app = application(11, offer, s, ApplicationStatus.APPLIED, true, null);
            when(placementStudentRepository.findById(11L)).thenReturn(Optional.of(app));

            assertThatThrownBy(() -> service.getCv(1L, 11L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("No CV uploaded");
        }
    }
}
