package com.esd.erp.controller;

import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.esd.erp.dto.EmployeeResponse;
import com.esd.erp.dto.GoogleLoginRequest;
import com.esd.erp.dto.LoginResponse;
import com.esd.erp.dto.RefreshTokenResponse;
import com.esd.erp.exception.ApiError;
import com.esd.erp.security.AuthCookieService;
import com.esd.erp.service.AuthService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "1. Authentication", description = "Google sign-in, current user, logout")
public class AuthController {

	private final AuthService authService;
	private final AuthCookieService authCookieService;

	public AuthController(AuthService authService, AuthCookieService authCookieService) {
		this.authService = authService;
		this.authCookieService = authCookieService;
	}

	@PostMapping("/google")
	@SecurityRequirements // public endpoint: no JWT needed
	@Operation(summary = "Sign in with Google", description = "Send the ID token from the Google Sign-In button. Returns our JWT with role ADMIN or USER.")
	@ApiResponse(responseCode = "200", description = "Logged in")
	@ApiResponse(responseCode = "400", description = "Missing token", content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "401", description = "Invalid / expired Google token", content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "403", description = "Not an employee, or not in Outreach", content = @Content(schema = @Schema(implementation = ApiError.class)))
	public ResponseEntity<Map<String, Object>> loginWithGoogle(
	        @Valid @RequestBody GoogleLoginRequest request,
	        HttpServletResponse response) {

	    LoginResponse login = authService.loginWithGoogle(request.idToken());

	    authCookieService.addAuthCookies(response, login.accessToken(), login.refreshToken());

	    return ResponseEntity.ok(Map.of(
	            "employee", login.employee(),
	            "expiresIn", login.expiresIn()
	    ));
	}
	
	@GetMapping("/me")
	@Operation(summary = "Current employee", description = "Used by the React app to check the saved token on page load.")
	public ResponseEntity<EmployeeResponse> me(Authentication authentication) {
		return ResponseEntity.ok(authService.currentEmployee(authentication.getName()));
	}

	@PostMapping("/logout")
	@Operation(summary = "Logout", description = "Revokes the current JWT on the server (by its jti).")
	@ApiResponse(responseCode = "204", description = "Logged out")
	public ResponseEntity<Void> logout(
	        @CookieValue(name = "access_token", required = false) String accessToken,
	        @CookieValue(name = "refresh_token", required = false) String refreshToken,
	        HttpServletResponse response) {

	    try {
	        if (refreshToken != null) {
	            authService.logoutByRefreshToken(refreshToken);
	        }
	        if (accessToken != null) {
	            authService.logout(accessToken);   // your existing method
	        }
	    } catch (Exception ignored) {
	        // token may already be invalid or revoked; still clear cookies below
	    }

	    authCookieService.clear(response);
	    return ResponseEntity.noContent().build();
	}

	@PostMapping("/refresh")
	public ResponseEntity<Map<String, Object>> refreshToken(
			@CookieValue(name = "refresh_token", required = false) String refreshToken, HttpServletResponse response) {

		if (refreshToken == null) {
			return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
		}
		RefreshTokenResponse r = authService.refreshToken(refreshToken);
		authCookieService.addAuthCookies(response, r.accessToken(), r.refreshToken());
		return ResponseEntity.ok(Map.of("expiresIn", r.expiresIn()));
	}
}
