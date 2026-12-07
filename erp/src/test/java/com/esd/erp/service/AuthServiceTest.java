package com.esd.erp.service;

import static com.esd.erp.TestData.JWT_SECRET;
import static com.esd.erp.TestData.department;
import static com.esd.erp.TestData.employee;
import static com.esd.erp.TestData.outreachAdmin;
import static com.esd.erp.TestData.outreachUser;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import com.esd.erp.dto.LoginResponse;
import com.esd.erp.entity.Department;
import com.esd.erp.entity.Employee;
import com.esd.erp.entity.Role;
import com.esd.erp.exception.ForbiddenException;
import com.esd.erp.exception.InvalidCredentialsException;
import com.esd.erp.exception.ServiceUnavailableException;
import com.esd.erp.repository.EmployeeRepository;
import com.esd.erp.repository.RefreshTokenRepository;
import com.esd.erp.security.GoogleTokenVerifier;
import com.esd.erp.security.GoogleTokenVerifier.GoogleUser;
import com.esd.erp.security.JwtService;
import com.esd.erp.security.RefreshTokenService;
import com.esd.erp.security.TokenDenylist;

import io.jsonwebtoken.Claims;

/** Google login, department check, role in token, logout. IDs AU-xx match the test case sheet. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AuthServiceTest {

    @Mock EmployeeRepository employeeRepository;
    @Mock GoogleTokenVerifier googleTokenVerifier;
    @Mock RefreshTokenRepository refreshTokenRepository;

    JwtService jwtService = new JwtService(JWT_SECRET, 3600, 3600);
    TokenDenylist denylist = new TokenDenylist();
    AuthService authService;
    RefreshTokenService refreshTokenService;

    @BeforeEach
    void setUp() {
        refreshTokenService = new RefreshTokenService(refreshTokenRepository, 3600);
        authService = new AuthService(employeeRepository, googleTokenVerifier, jwtService, denylist, refreshTokenService);
    }

    private void googleSays(String email) {
        when(googleTokenVerifier.verify("google-id-token"))
                .thenReturn(new GoogleUser(email, "Name", "https://pic"));
    }

    @Test
    @DisplayName("AU-01 ADMIN Outreach employee gets a JWT with role ADMIN")
    void adminLogin() {
        Employee admin = outreachAdmin();
        googleSays("admin@gmail.com");
        when(employeeRepository.findByEmailIgnoreCase("admin@gmail.com")).thenReturn(Optional.of(admin));

        LoginResponse res = authService.loginWithGoogle("google-id-token");

        assertThat(res.tokenType()).isEqualTo("Bearer");
        assertThat(res.expiresIn()).isEqualTo(3600);
        assertThat(res.employee().role()).isEqualTo("ADMIN");
        assertThat(res.employee().pictureUrl()).isEqualTo("https://pic");
        Claims claims = jwtService.parseToken(res.accessToken());
        assertThat(claims.getSubject()).isEqualTo("admin@gmail.com");
        assertThat(claims.get("role", String.class)).isEqualTo("ADMIN");
    }

    @Test
    @DisplayName("AU-02 USER Outreach employee gets a JWT with role USER")
    void userLogin() {
        googleSays("user@gmail.com");
        when(employeeRepository.findByEmailIgnoreCase("user@gmail.com")).thenReturn(Optional.of(outreachUser()));

        LoginResponse res = authService.loginWithGoogle("google-id-token");

        assertThat(jwtService.parseToken(res.accessToken()).get("role", String.class)).isEqualTo("USER");
    }

    @Test
    @DisplayName("AU-03 Google account that is not an employee is rejected (403)")
    void unknownEmail() {
        googleSays("stranger@gmail.com");
        when(employeeRepository.findByEmailIgnoreCase("stranger@gmail.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.loginWithGoogle("google-id-token"))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("is not registered as an employee");
    }

    @Test
    @DisplayName("AU-04 employee from another department is rejected (403)")
    void notOutreach() {
        Employee accounts = employee(3, "accounts.staff@gmail.com", Role.USER, department(2, "Accounts"));
        googleSays("accounts.staff@gmail.com");
        when(employeeRepository.findByEmailIgnoreCase("accounts.staff@gmail.com")).thenReturn(Optional.of(accounts));

        assertThatThrownBy(() -> authService.loginWithGoogle("google-id-token"))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("Outreach department");
    }

    @Test
    @DisplayName("AU-05 invalid Google token is rejected (401)")
    void invalidGoogleToken() {
        when(googleTokenVerifier.verify("bad"))
                .thenThrow(new InvalidCredentialsException("Invalid Google sign-in token"));

        assertThatThrownBy(() -> authService.loginWithGoogle("bad"))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    @DisplayName("AU-06 Google unreachable gives 503, not 500")
    void googleDown() {
        when(googleTokenVerifier.verify("google-id-token"))
                .thenThrow(new ServiceUnavailableException("Could not contact Google", new IOException("timeout")));

        assertThatThrownBy(() -> authService.loginWithGoogle("google-id-token"))
                .isInstanceOf(ServiceUnavailableException.class);
    }

    @Test
    @DisplayName("AU-07 logout puts the token's jti on the denylist")
    void logoutRevokesToken() {
        String token = jwtService.generateToken(outreachAdmin());
        String jti = jwtService.parseToken(token).getId();

        authService.logout(token);

        assertThat(denylist.isRevoked(jti)).isTrue();
    }

    @Test
    @DisplayName("AU-08 logout with a garbage token does not throw")
    void logoutGarbage() {
        assertThatCode(() -> authService.logout("not-a-jwt")).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("AU-09 Department name check is case-insensitive")
    void departmentCaseInsensitive() {
        Employee e = employee(4, "x@gmail.com", Role.USER, department(3, "OUTREACH"));
        googleSays("x@gmail.com");
        when(employeeRepository.findByEmailIgnoreCase("x@gmail.com")).thenReturn(Optional.of(e));

        assertThat(authService.loginWithGoogle("google-id-token").employee().department())
                .isEqualTo("OUTREACH");
        assertThat(Department.OUTREACH).isEqualTo("Outreach");
    }
}
