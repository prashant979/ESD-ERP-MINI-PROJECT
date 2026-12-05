package com.esd.erp.controller;

import com.esd.erp.dto.*;
import com.esd.erp.entity.ApplicationStatus;
import com.esd.erp.service.PlacementService;
import com.esd.erp.service.PlacementService.CvFile;
import com.esd.erp.service.PlacementService.StudentFilter;
import com.esd.erp.exception.ApiError;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

/**
 * Use case 8.6. Read endpoints: ADMIN or USER. Selection endpoints: ADMIN only (see SecurityConfig).
 */
@RestController
@RequestMapping("/api/placements")
@Validated
@Tag(name = "2. Placement selection", description = "Offers, eligible / applied students, selection")
public class PlacementController {

    private final PlacementService placementService;

    public PlacementController(PlacementService placementService) {
        this.placementService = placementService;
    }

    @GetMapping
    @Operation(summary = "List all offers", description = "Every organisation offer with eligible, applied and selected counts. ADMIN or USER.")
    public List<OfferSummaryResponse> listOffers() {
        return placementService.listOffers();
    }

    @GetMapping("/{placementId}")
    @Operation(summary = "Get one offer", description = "Organisation, HR contact, rules (domains, specialisations, minimum grade) and counts.")
    @ApiResponse(responseCode = "404", description = "Offer not found", content = @Content(schema = @Schema(implementation = ApiError.class)))
    public OfferDetailResponse getOffer(@PathVariable Long placementId) {
        return placementService.getOffer(placementId);
    }

    @GetMapping("/{placementId}/students/eligible")
    @Operation(summary = "Eligible students",
            description = "Students whose domain, specialisation and CGPA satisfy the offer. All filters are optional.")
    public List<StudentRowResponse> eligibleStudents(
            @PathVariable Long placementId,
            @Parameter(description = "Minimum CGPA, 0-10") @RequestParam(required = false) @DecimalMin("0.0") @DecimalMax("10.0") BigDecimal minGrade,
            @RequestParam(required = false) Long domainId,
            @RequestParam(required = false) Long specialisationId,
            @Parameter(description = "Roll number or name") @RequestParam(required = false) @Size(max = 50) String search) {
        return placementService.eligibleStudents(placementId,
                new StudentFilter(minGrade, domainId, specialisationId, null, search));
    }

    @GetMapping("/{placementId}/students/applied")
    @Operation(summary = "Applied students",
            description = "Students who applied (use case 8.5). 'eligible' shows whether they still meet the offer's rules.")
    public List<StudentRowResponse> appliedStudents(
            @PathVariable Long placementId,
            @Parameter(description = "Minimum CGPA, 0-10") @RequestParam(required = false) @DecimalMin("0.0") @DecimalMax("10.0") BigDecimal minGrade,
            @RequestParam(required = false) Long domainId,
            @RequestParam(required = false) Long specialisationId,
            @RequestParam(required = false) ApplicationStatus status,
            @Parameter(description = "Roll number or name") @RequestParam(required = false) @Size(max = 50) String search) {
        return placementService.appliedStudents(placementId,
                new StudentFilter(minGrade, domainId, specialisationId, status, search));
    }

    @PostMapping("/{placementId}/selections")
    @Operation(summary = "Select students (ADMIN)",
            description = "All-or-nothing. Fails with 409 if a student is not eligible, already selected, "
                    + "selected by another organisation, or the intake is full.")
    @ApiResponse(responseCode = "200", description = "Selected")
    @ApiResponse(responseCode = "403", description = "Role is USER", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Business rule broken", content = @Content(schema = @Schema(implementation = ApiError.class)))
    public SelectionResponse select(@PathVariable Long placementId,
                                    @Valid @RequestBody SelectionRequest request) {
        return placementService.selectStudents(placementId, request);
    }

    @DeleteMapping("/{placementId}/selections/{studentId}")
    @Operation(summary = "Undo a selection (ADMIN)",
            description = "Applicant goes back to APPLIED; a direct selection (never applied) is removed.")
    @ApiResponse(responseCode = "204", description = "Selection removed")
    public ResponseEntity<Void> unselect(@PathVariable Long placementId, @PathVariable Long studentId) {
        placementService.unselectStudent(placementId, studentId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{placementId}/applications/{applicationId}/cv")
    @Operation(summary = "Applicant CV (PDF)")
    @ApiResponse(responseCode = "404", description = "No CV", content = @Content(schema = @Schema(implementation = ApiError.class)))
    public ResponseEntity<Resource> downloadCv(@PathVariable Long placementId,
                                               @PathVariable Long applicationId) {
        CvFile cv = placementService.getCv(placementId, applicationId);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(cv.downloadName()).build().toString())
                .body(new FileSystemResource(cv.path()));
    }
}
