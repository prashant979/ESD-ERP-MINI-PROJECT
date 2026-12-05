package com.esd.erp.controller;

import com.esd.erp.config.SecurityConfig;
import com.esd.erp.dto.SelectionRequest;
import com.esd.erp.dto.SelectionResponse;
import com.esd.erp.exception.ConflictException;
import com.esd.erp.exception.ResourceNotFoundException;
import com.esd.erp.security.JsonAccessDeniedHandler;
import com.esd.erp.security.JsonAuthenticationEntryPoint;
import com.esd.erp.security.JwtService;
import com.esd.erp.security.TokenDenylist;
import com.esd.erp.service.PlacementService;
import com.esd.erp.service.PlacementService.StudentFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static com.esd.erp.TestData.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Web layer + real security rules (JWT filter, RBAC, validation, error mapping).
 * The service is mocked, so no database is needed. IDs API-xx match the test case sheet.
 */
@WebMvcTest(controllers = PlacementController.class)
@Import({SecurityConfig.class, JwtService.class, TokenDenylist.class,
        JsonAuthenticationEntryPoint.class, JsonAccessDeniedHandler.class})
@TestPropertySource(properties = {
        "jwt.secret=" + JWT_SECRET,
        "jwt.expiration-seconds=3600",
        "app.cors.allowed-origin=http://localhost:5173"
})
class PlacementControllerTest {

    @Autowired MockMvc mvc;
    @Autowired JwtService jwtService;
    @Autowired TokenDenylist tokenDenylist;

    @MockitoBean PlacementService placementService;

    @TempDir Path tempDir;

    String adminToken;
    String userToken;

    @BeforeEach
    void tokens() {
        adminToken = "Bearer " + jwtService.generateToken(outreachAdmin());
        userToken = "Bearer " + jwtService.generateToken(outreachUser());
        when(placementService.listOffers()).thenReturn(List.of());
    }

    // ---------------- Authentication ----------------

    @Test
    @DisplayName("API-01 no token gives 401 JSON")
    void noToken() throws Exception {
        mvc.perform(get("/api/placements"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Authentication required"));
    }

    @Test
    @DisplayName("API-02 USER can read offers")
    void userCanRead() throws Exception {
        mvc.perform(get("/api/placements").header(HttpHeaders.AUTHORIZATION, userToken))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("API-03 ADMIN can read offers")
    void adminCanRead() throws Exception {
        mvc.perform(get("/api/placements").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("API-04 tampered token gives 401")
    void tamperedToken() throws Exception {
        String bad = adminToken.substring(0, adminToken.length() - 3) + (adminToken.endsWith("abc") ? "xyz" : "abc");
        mvc.perform(get("/api/placements").header(HttpHeaders.AUTHORIZATION, bad))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("API-05 logged-out (revoked) token gives 401")
    void revokedToken() throws Exception {
        String raw = adminToken.substring("Bearer ".length());
        var claims = jwtService.parseToken(raw);
        tokenDenylist.revoke(claims.getId(), claims.getExpiration().toInstant());

        mvc.perform(get("/api/placements").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isUnauthorized());
    }

    // ---------------- RBAC ----------------

    @Test
    @DisplayName("API-06 USER cannot select students (403) and the service is never called")
    void userCannotSelect() throws Exception {
        mvc.perform(post("/api/placements/1/selections").header(HttpHeaders.AUTHORIZATION, userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentIds\":[1,11]}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("Only ADMIN")));
        verify(placementService, never()).selectStudents(anyLong(), any());
    }

    @Test
    @DisplayName("API-07 ADMIN selects students (200)")
    void adminSelects() throws Exception {
        when(placementService.selectStudents(eq(1L), any(SelectionRequest.class)))
                .thenReturn(new SelectionResponse(2, 2, 1, List.of("MT2025001", "IMT2022002")));

        mvc.perform(post("/api/placements/1/selections").header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentIds\":[1,11],\"comments\":\"Cleared all rounds\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.selectedNow").value(2))
                .andExpect(jsonPath("$.remainingSeats").value(1));
    }

    @Test
    @DisplayName("API-08 USER cannot undo a selection (403); ADMIN can (204)")
    void undoRoles() throws Exception {
        mvc.perform(delete("/api/placements/1/selections/1").header(HttpHeaders.AUTHORIZATION, userToken))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/placements/1/selections/1").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isNoContent());
        verify(placementService, times(1)).unselectStudent(1L, 1L);
    }

    // ---------------- Validation (400 / 415 / 405) ----------------

    @Test
    @DisplayName("API-09 empty studentIds gives 400 with a field error")
    void emptySelection() throws Exception {
        mvc.perform(post("/api/placements/1/selections").header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentIds\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.studentIds").value("Select at least one student"));
    }

    @Test
    @DisplayName("API-10 malformed JSON gives 400")
    void malformedJson() throws Exception {
        mvc.perform(post("/api/placements/1/selections").header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentIds\": [1,"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Malformed JSON request body"));
    }

    @Test
    @DisplayName("API-11 wrong content type gives 415")
    void wrongContentType() throws Exception {
        mvc.perform(post("/api/placements/1/selections").header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("1,2"))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    @DisplayName("API-12 minGrade outside 0-10 gives 400")
    void minGradeOutOfRange() throws Exception {
        mvc.perform(get("/api/placements/1/students/eligible").param("minGrade", "15")
                        .header(HttpHeaders.AUTHORIZATION, userToken))
                .andExpect(status().isBadRequest());
        verify(placementService, never()).eligibleStudents(anyLong(), any());
    }

    @Test
    @DisplayName("API-13 non-numeric domainId gives 400")
    void badDomainId() throws Exception {
        mvc.perform(get("/api/placements/1/students/eligible").param("domainId", "abc")
                        .header(HttpHeaders.AUTHORIZATION, userToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid value for parameter 'domainId'"));
    }

    @Test
    @DisplayName("API-14 unknown status value gives 400")
    void badStatus() throws Exception {
        mvc.perform(get("/api/placements/1/students/applied").param("status", "XYZ")
                        .header(HttpHeaders.AUTHORIZATION, userToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("API-15 unsupported HTTP method gives 405")
    void wrongMethod() throws Exception {
        mvc.perform(put("/api/placements").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isMethodNotAllowed());
    }

    // ---------------- Filters reach the service ----------------

    @Test
    @DisplayName("API-16 filters are passed to the service")
    void filtersPassed() throws Exception {
        when(placementService.eligibleStudents(anyLong(), any())).thenReturn(List.of());

        mvc.perform(get("/api/placements/1/students/eligible")
                        .param("minGrade", "8.5").param("domainId", "3")
                        .param("specialisationId", "2").param("search", "mt2025")
                        .header(HttpHeaders.AUTHORIZATION, userToken))
                .andExpect(status().isOk());

        ArgumentCaptor<StudentFilter> f = ArgumentCaptor.forClass(StudentFilter.class);
        verify(placementService).eligibleStudents(eq(1L), f.capture());
        assertThat(f.getValue().minGrade()).isEqualByComparingTo(new BigDecimal("8.5"));
        assertThat(f.getValue().domainId()).isEqualTo(3L);
        assertThat(f.getValue().specialisationId()).isEqualTo(2L);
        assertThat(f.getValue().search()).isEqualTo("mt2025");
    }

    // ---------------- Business errors mapped to status codes ----------------

    @Test
    @DisplayName("API-17 business rule failure gives 409 with the reason")
    void conflict() throws Exception {
        when(placementService.selectStudents(eq(1L), any()))
                .thenThrow(new ConflictException("MT2025003 is not eligible for this offer"));

        mvc.perform(post("/api/placements/1/selections").header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentIds\":[3]}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("MT2025003 is not eligible for this offer"));
    }

    @Test
    @DisplayName("API-18 unknown offer gives 404")
    void notFound() throws Exception {
        when(placementService.getOffer(999L)).thenThrow(new ResourceNotFoundException("Offer not found: 999"));

        mvc.perform(get("/api/placements/999").header(HttpHeaders.AUTHORIZATION, userToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Offer not found: 999"));
    }

    @Test
    @DisplayName("API-19 truly unexpected error gives 500 with a safe message (no stack trace)")
    void unexpected() throws Exception {
        when(placementService.listOffers()).thenThrow(new IllegalStateException("db exploded"));

        mvc.perform(get("/api/placements").header(HttpHeaders.AUTHORIZATION, userToken))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("Something went wrong. Please try again."));
    }

    // ---------------- CV and CORS ----------------

    @Test
    @DisplayName("API-20 CV is returned as an inline PDF")
    void cvDownload() throws Exception {
        Path pdf = Files.writeString(tempDir.resolve("MT2025001.pdf"), "%PDF-1.4 test");
        when(placementService.getCv(1L, 11L)).thenReturn(new PlacementService.CvFile(pdf, "MT2025001_CV.pdf"));

        mvc.perform(get("/api/placements/1/applications/11/cv").header(HttpHeaders.AUTHORIZATION, userToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("MT2025001_CV.pdf")));
    }

    @Test
    @DisplayName("API-21 CORS preflight from the React origin is allowed")
    void corsPreflight() throws Exception {
        mvc.perform(options("/api/placements/1/selections")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization,Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"));
    }

    @Test
    @DisplayName("API-22 CORS preflight from an unknown origin is refused")
    void corsOtherOrigin() throws Exception {
        mvc.perform(options("/api/placements")
                        .header(HttpHeaders.ORIGIN, "http://evil.example.com")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isForbidden());
    }
}
