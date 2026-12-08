package com.esd.erp.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.esd.erp.dto.EmployeeResponse;
import com.esd.erp.dto.LoginResponse;
import com.esd.erp.dto.RefreshTokenResponse;
import com.esd.erp.entity.Department;
import com.esd.erp.entity.Employee;
import com.esd.erp.exception.ForbiddenException;
import com.esd.erp.exception.ResourceNotFoundException;
import com.esd.erp.repository.EmployeeRepository;
import com.esd.erp.security.GoogleTokenVerifier;
import com.esd.erp.security.GoogleTokenVerifier.GoogleUser;
import com.esd.erp.security.JwtService;
import com.esd.erp.security.RefreshTokenService;
import com.esd.erp.security.TokenDenylist;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;

/**
 * Login flow:
 *  1. Browser signs in with Google and sends us Google's ID token.
 *  2. We verify that token with Google's public keys (GoogleTokenVerifier).
 *  3. The verified email must belong to an employee of the Outreach department.
 *  4. We issue our own JWT carrying the employee's role (ADMIN / USER).
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final EmployeeRepository employeeRepository;
    private final GoogleTokenVerifier googleTokenVerifier;
    private final JwtService jwtService;
    private final TokenDenylist tokenDenylist;
    private final RefreshTokenService refreshTokenService;

    public AuthService(EmployeeRepository employeeRepository,
                       GoogleTokenVerifier googleTokenVerifier,
                       JwtService jwtService,
                       TokenDenylist tokenDenylist,
                       RefreshTokenService refreshTokenService) {
    	
        this.employeeRepository = employeeRepository;
        this.googleTokenVerifier = googleTokenVerifier;
        this.jwtService = jwtService;
        this.tokenDenylist = tokenDenylist;
        this.refreshTokenService = refreshTokenService;
    }

    @Transactional
    public LoginResponse loginWithGoogle(String idToken) {
        GoogleUser googleUser = googleTokenVerifier.verify(idToken);

        Employee employee = employeeRepository.findByEmailIgnoreCase(googleUser.email())
                .orElseThrow(() -> {
                    log.info("Google login rejected, not an employee: {}", googleUser.email());
                    return new ForbiddenException("The Google account " + googleUser.email()
                            + " is not registered as an employee");
                });

        if (!Department.OUTREACH.equalsIgnoreCase(employee.getDepartment().getName())) {
            log.info("Google login rejected, department {}: {}",
                    employee.getDepartment().getName(), googleUser.email());
            throw new ForbiddenException("Access restricted to the Outreach department");
        }

        log.info("Login: {} as {}", employee.getEmail(), employee.getRole());
        return new LoginResponse(
                jwtService.generateToken(employee),
                refreshTokenService.createRefreshToken(employee), // refreshToken setting
                "Bearer",
                jwtService.getExpirationSeconds(),
                EmployeeResponse.from(employee, googleUser.pictureUrl()));
    }

    @Transactional(readOnly = true)
    public EmployeeResponse currentEmployee(String email) {
        return employeeRepository.findByEmailIgnoreCase(email)
                .map(e -> EmployeeResponse.from(e, null))
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
    }

    /** Server-side logout: the token's jti is denied until the token would have expired. */
    public void logout(String bearerToken) {
        try {
            Claims claims = jwtService.parseToken(bearerToken);
            tokenDenylist.revoke(claims.getId(), claims.getExpiration().toInstant());
        } catch (JwtException | IllegalArgumentException ex) {
            // Already invalid: nothing to revoke.
        }
    }
    
    @Transactional
    public RefreshTokenResponse refreshToken(String refreshToken) {
    	// 1. Validate old refresh token and rotate it
    	
        RefreshTokenService.RotationResult result =
                refreshTokenService.rotateRefreshToken(
                        refreshToken
                );

        Employee employee = result.employee();

        // 2. Generate new access token
        String newAccessToken =
                jwtService.generateToken(employee);

        // 3. Get new refresh token
        String newRefreshToken = result.refreshToken();

        // 4. Return new token pair
        RefreshTokenResponse response =
                new RefreshTokenResponse(
                        newAccessToken,
                        newRefreshToken,
                        jwtService.getExpirationSeconds()
                );
        return response;
    }
    
    // AuthService
    public void logoutByRefreshToken(String rawToken) {
        refreshTokenService.revoke(rawToken);
    }
    
}
